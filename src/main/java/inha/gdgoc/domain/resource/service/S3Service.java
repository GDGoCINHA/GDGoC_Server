package inha.gdgoc.domain.resource.service;

import inha.gdgoc.domain.resource.enums.S3KeyType;
import inha.gdgoc.domain.resource.exception.ResourceErrorCode;
import inha.gdgoc.domain.resource.exception.ResourceException;
import inha.gdgoc.global.config.s3.S3Properties;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.exception.GlobalErrorCode;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.GetUrlRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@Service
@RequiredArgsConstructor
public class S3Service {

    private static final Duration PRIVATE_URL_TTL = Duration.ofMinutes(10);

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final S3Properties s3Properties;

    public String upload(Long userId, S3KeyType s3key, MultipartFile file) throws IOException {
        UploadFilePolicy.validateType(s3key, file.getOriginalFilename(), file.getContentType());
        UploadFilePolicy.validateContent(file);
        String key = buildKey(userId, s3key, file.getOriginalFilename());

        PutObjectRequest putReq = PutObjectRequest.builder()
            .bucket(s3Properties.getBucket())
            .key(key)
            .contentType(file.getContentType())
            .build();

        s3Client.putObject(putReq, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        return key;
    }

    /** 공개 파일만 받는다. 지원서 파일은 서버가 내용을 검사하고, 제출한 뒤 바꿔치지 못하게 {@link #upload} 로 올린다. */
    public PresignedUpload createPresignedUpload(
        Long userId,
        S3KeyType s3key,
        String originalFileName,
        String contentType,
        long fileSize
    ) {
        if (!s3key.isPubliclyReadable()) {
            throw new ResourceException(ResourceErrorCode.PRIVATE_FILE_PRESIGN_NOT_ALLOWED);
        }
        UploadFilePolicy.validateType(s3key, originalFileName, contentType);
        String safeContentType = contentType == null || contentType.isBlank()
            ? "application/octet-stream"
            : contentType;
        String key = buildKey(userId, s3key, originalFileName);
        PutObjectRequest putReq = PutObjectRequest.builder()
            .bucket(s3Properties.getBucket())
            .key(key)
            .contentType(safeContentType)
            // 크기까지 서명해야 신고한 크기와 다른 파일을 S3 가 거절한다.
            .contentLength(fileSize)
            .build();
        PutObjectPresignRequest presignReq = PutObjectPresignRequest.builder()
            .signatureDuration(Duration.ofMinutes(5))
            .putObjectRequest(putReq)
            .build();
        PresignedPutObjectRequest presignedReq = s3Presigner.presignPutObject(presignReq);
        return new PresignedUpload(key, presignedReq.url().toExternalForm(), getPublicFileUrl(key));
    }

    /** 공개 파일을 읽는 주소. CDN 이 설정돼 있으면 CDN, 아니면 S3 주소다. 지원서·증빙에는 쓰지 않는다. */
    public String getPublicFileUrl(String key) {
        String s3Url = getS3FileUrl(key);
        String publicBaseUrl = s3Properties.getPublicBaseUrl();
        if (publicBaseUrl == null || publicBaseUrl.isBlank()) {
            return s3Url;
        }
        // 한글·공백이 든 키의 인코딩을 S3 주소와 똑같이 맞추려고 경로를 그대로 옮긴다.
        return publicBaseUrl + URI.create(s3Url).getRawPath();
    }

    private String getS3FileUrl(String key) {
        return s3Client.utilities()
            .getUrl(GetUrlRequest.builder().bucket(s3Properties.getBucket()).key(key).build())
            .toExternalForm();
    }

    /**
     * 개인정보가 담긴 파일(지원서·증빙)을 여는 짧은 서명 URL. 만료되므로 저장하지 말고 응답을 만들 때마다 부른다.
     *
     * @param stored S3 키, 또는 과거 데이터처럼 전체 URL. 우리 버킷이 아닌 URL 은 그대로 돌려준다
     */
    public String getPrivateFileUrl(String stored) {
        if (isForeignUrl(stored)) {
            return stored;
        }
        GetObjectRequest getReq = GetObjectRequest.builder()
            .bucket(s3Properties.getBucket())
            .key(toKey(stored))
            .responseContentDisposition("attachment")
            .build();
        return s3Presigner.presignGetObject(GetObjectPresignRequest.builder()
            .signatureDuration(PRIVATE_URL_TTL)
            .getObjectRequest(getReq)
            .build()).url().toExternalForm();
    }

    /**
     * 개인정보가 담긴 파일을 연다. 부르는 쪽이 권한을 확인하고, 스트림을 끝까지 읽거나 닫아야 한다.
     *
     * @param stored S3 키, 또는 우리 버킷의 전체 URL
     */
    public PrivateFile openPrivateFile(String stored) {
        if (isForeignUrl(stored)) {
            throw new BusinessException(GlobalErrorCode.RESOURCE_NOT_FOUND);
        }
        try {
            ResponseInputStream<GetObjectResponse> object = s3Client.getObject(
                GetObjectRequest.builder().bucket(s3Properties.getBucket()).key(toKey(stored)).build());
            return new PrivateFile(object, object.response().contentLength());
        } catch (NoSuchKeyException e) {
            throw new BusinessException(GlobalErrorCode.RESOURCE_NOT_FOUND);
        }
    }

    /** 과거 데이터에 남아 있는, 우리 버킷이 아닌 곳의 주소인가. */
    public boolean isForeignUrl(String stored) {
        return isUrl(stored) && !stored.startsWith(getBucketUrl());
    }

    private String toKey(String stored) {
        return isUrl(stored)
            ? URLDecoder.decode(
                stored.substring(getBucketUrl().length()).replace("+", "%2B"), StandardCharsets.UTF_8)
            : stored;
    }

    private static boolean isUrl(String stored) {
        return stored.startsWith("http://") || stored.startsWith("https://");
    }

    private String getBucketUrl() {
        return getS3FileUrl("_").replaceAll("_$", "");
    }

    /**
     * 객체의 크기를 바이트로 반환한다. 키가 없으면 null.
     *
     * <p>presigned 업로드는 서버가 완료를 알 수 없으므로, 첨부를 저장하기 전에 이 호출로 실제 업로드 여부를 확인한다.
     */
    public Long getObjectSize(String key) {
        try {
            HeadObjectResponse res = s3Client.headObject(
                HeadObjectRequest.builder().bucket(s3Properties.getBucket()).key(key).build());
            return res.contentLength();
        } catch (NoSuchKeyException e) {
            // HeadObject는 응답 본문이 없어 SDK가 <Code>를 못 읽는데, DefaultS3BaseClientBuilder가 기본
            // 등록하는 ExceptionTranslationInterceptor가 이를 보정해 404를 NoSuchKeyException으로 바꿔준다.
            return null;
        }
    }

    private String buildKey(Long userId, S3KeyType s3key, String originalFileName) {
        String safeFileName = originalFileName == null || originalFileName.isBlank()
            ? "file"
            : originalFileName.replaceAll("[\\\\/]", "_");
        String fileName = UUID.randomUUID() + "-" + safeFileName;
        return s3key.prefixOf(userId) + fileName;
    }

    public record PrivateFile(InputStream content, long size) {
    }

    /** @param publicUrl 업로드한 뒤 읽을 주소 */
    public record PresignedUpload(String key, String uploadUrl, String publicUrl) {
    }
}
