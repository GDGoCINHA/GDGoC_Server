package inha.gdgoc.domain.resource.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import inha.gdgoc.domain.auth.service.AuthService;
import inha.gdgoc.domain.resource.dto.request.PresignedUploadRequest;
import inha.gdgoc.domain.resource.dto.response.PresignedUploadResponse;
import inha.gdgoc.domain.resource.enums.S3KeyType;
import inha.gdgoc.domain.resource.exception.ResourceErrorCode;
import inha.gdgoc.domain.resource.exception.ResourceException;
import inha.gdgoc.global.config.s3.S3Properties;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.exception.GlobalErrorCode;
import java.io.ByteArrayInputStream;
import java.util.List;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Utilities;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** 서명은 로컬 계산이라 네트워크 없이 실제 S3Presigner 로 검증한다. */
class ResourceServiceTest {

    private static final String S3_BASE = "https://test-bucket.s3.ap-northeast-2.amazonaws.com";
    private static final String CDN_BASE = "https://cdn.example.com";

    private final S3Client s3Client = mock(S3Client.class);
    private final S3Properties properties = new S3Properties();
    private S3Service s3Service;
    private ResourceService resourceService;

    @BeforeEach
    void setUp() {
        properties.setBucket("test-bucket");
        S3Presigner presigner = S3Presigner.builder()
                .region(Region.AP_NORTHEAST_2)
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("test", "test")))
                .build();
        AuthService authService = mock(AuthService.class);
        when(authService.getAuthenticationUserId(any())).thenReturn(7L);
        when(s3Client.utilities())
                .thenReturn(S3Utilities.builder().region(Region.AP_NORTHEAST_2).build());
        s3Service = new S3Service(s3Client, presigner, properties);
        resourceService = new ResourceService(s3Service, authService);
    }

    @ParameterizedTest
    @CsvSource({
        "a.html, text/html, boardFree",
        "a.svg, image/svg+xml, boardFree",
        "a.php, application/octet-stream, recruitCore",
        "a.jsp, application/octet-stream, recruitCore",
        "a.png, text/html, boardFree",
        "a.html, image/png, boardFree",
        "a, application/octet-stream, recruitCore",
        "a.html., application/octet-stream, recruitCore",
        "a.zip, application/zip, profile",
        "a.pdf, application/pdf, club",
        "a.zip, application/zip, recruitMember"
    })
    void uploadPolicy_rejectsDisallowedType(String name, String contentType, S3KeyType type) {
        assertThatThrownBy(() -> UploadFilePolicy.validateType(type, name, contentType))
                .isInstanceOf(ResourceException.class);
    }

    @ParameterizedTest
    @CsvSource({
        "이력서.PDF, application/pdf, recruitCore",
        "a.docx, application/vnd.openxmlformats-officedocument.wordprocessingml.document, recruitCore",
        "a.zip, application/x-zip-compressed, recruitCore",
        "a.zip, application/octet-stream, recruitCore",
        "증빙.jpg, image/jpeg, recruitMember",
        "image.png, image/png, boardNotice",
        "a.hwp, application/x-hwp, boardNotice",
        "a.webp, image/webp, landing",
        "a.jpeg, image/jpeg, clubPost",
        "a.pdf, application/pdf, clubGoal"
    })
    void uploadPolicy_acceptsTypesTheWebSends(String name, String contentType, S3KeyType type) {
        assertThatCode(() -> UploadFilePolicy.validateType(type, name, contentType)).doesNotThrowAnyException();
    }

    @Test
    void presignedUpload_appliesPolicyAndKeepsOwnerInKey() {
        assertThatThrownBy(() -> presign("a.html", "text/html", 10L, S3KeyType.boardFree))
                .isInstanceOf(ResourceException.class);
        assertThat(presign("a.png", "image/png", 10L, S3KeyType.boardFree).key()).startsWith("user/7/board/free/");
    }

    /** 크기를 서명하지 않으면 1바이트라고 신고하고 몇 GB 를 올릴 수 있다. */
    @Test
    void presignedUpload_signsContentLength() {
        assertThat(presign("a.png", "image/png", 10L, S3KeyType.boardFree).uploadUrl())
                .contains("content-length")
                .contains("content-type");
    }

    @Test
    void multipartUpload_rejectsHtmlDisguisedAsPng() {
        MockMultipartFile disguised = new MockMultipartFile(
                "file", "a.png", "image/png", "<html><script>1</script></html>".getBytes());

        assertThatThrownBy(() -> resourceService.uploadImage(null, disguised, S3KeyType.club))
                .isInstanceOf(ResourceException.class);
        verify(s3Client, never()).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void multipartUpload_acceptsRealPng() {
        MockMultipartFile png = new MockMultipartFile("file", "a.png", "image/png",
                new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0});

        assertThat(resourceService.uploadImage(null, png, S3KeyType.club).getS3Key())
                .startsWith("user/7/club/");
    }

    @Test
    void privateFileUrl_isSignedAndExpires() {
        assertThat(s3Service.getPrivateFileUrl("user/7/recruit/core/a.pdf"))
                .contains("user/7/recruit/core/a.pdf", "X-Amz-Signature=", "X-Amz-Expires=600");
    }

    /** 예전 부원 지원서는 키가 아니라 전체 URL 로 저장돼 있다. */
    @Test
    void privateFileUrl_signsLegacyUrlOfOurBucket() {
        String key = "user/0/recruit/member/uuid-내 증빙+1.pdf";

        String fromLegacy = s3Service.getPrivateFileUrl(s3Service.getPublicFileUrl(key));

        assertThat(fromLegacy).contains("X-Amz-Signature=");
        assertThat(fromLegacy.split("\\?")[0]).isEqualTo(s3Service.getPrivateFileUrl(key).split("\\?")[0]);
    }

    @Test
    void privateFileUrl_keepsForeignUrl() {
        assertThat(s3Service.getPrivateFileUrl("https://cdn.example.com/legacy.pdf"))
                .isEqualTo("https://cdn.example.com/legacy.pdf");
    }

    @ParameterizedTest
    @CsvSource({
        "user/7/recruit/core/a b.pdf, user/7/recruit/core/a b.pdf",
        S3_BASE + "/user/0/recruit/member/a%20b.pdf, user/0/recruit/member/a b.pdf",
    })
    void openPrivateFile_readsOurBucketByKey(String stored, String key) throws Exception {
        when(s3Client.getObject(GetObjectRequest.builder().bucket("test-bucket").key(key).build()))
                .thenReturn(new ResponseInputStream<>(
                        GetObjectResponse.builder().contentLength(3L).build(),
                        new ByteArrayInputStream(new byte[] {1, 2, 3})));

        S3Service.PrivateFile file = s3Service.openPrivateFile(stored);

        assertThat(file.size()).isEqualTo(3);
        assertThat(file.content()).hasBinaryContent(new byte[] {1, 2, 3});
    }

    /** 우리 서버가 임의의 바깥 주소로 요청을 보내게 만들면 안 된다. */
    @Test
    void openPrivateFile_rejectsForeignUrlAndMissingFile() {
        when(s3Client.getObject(any(GetObjectRequest.class))).thenThrow(NoSuchKeyException.builder().build());

        for (String stored : List.of("https://cdn.example.com/legacy.pdf", "user/7/recruit/core/gone.pdf")) {
            assertThatThrownBy(() -> s3Service.openPrivateFile(stored))
                    .isInstanceOfSatisfying(BusinessException.class, ex ->
                            assertThat(ex.getErrorCode()).isEqualTo(GlobalErrorCode.RESOURCE_NOT_FOUND));
        }
    }

    /** CDN 을 켜도 예전 지원서의 S3 전체 주소는 계속 서명돼야 한다. */
    @Test
    void privateFileUrl_signsLegacyS3UrlWhenCdnIsSet() {
        properties.setPublicBaseUrl(CDN_BASE);

        assertThat(s3Service.getPrivateFileUrl(S3_BASE + "/user/0/recruit/member/a.pdf"))
                .startsWith(S3_BASE + "/user/0/recruit/member/a.pdf?")
                .contains("X-Amz-Signature=");
    }

    @ParameterizedTest
    @CsvSource(value = {"NULL", "''"}, nullValues = "NULL")
    void publicFileUrl_usesS3WhenCdnIsNotSet(String publicBaseUrl) {
        properties.setPublicBaseUrl(publicBaseUrl);

        assertThat(s3Service.getPublicFileUrl("user/7/profile/a.png"))
                .isEqualTo(S3_BASE + "/user/7/profile/a.png");
    }

    @Test
    void publicFileUrl_encodesKeyOnCdn() {
        properties.setPublicBaseUrl(CDN_BASE);

        assertThat(s3Service.getPublicFileUrl("user/7/board/free/내 사진+1#?.png"))
                .isEqualTo(CDN_BASE + "/user/7/board/free/%EB%82%B4%20%EC%82%AC%EC%A7%84%2B1%23%3F.png");
    }

    @Test
    void presignedUpload_uploadsToS3AndReadsFromCdn() {
        properties.setPublicBaseUrl(CDN_BASE);

        PresignedUploadResponse response = presign("a.png", "image/png", 10L, S3KeyType.landing);

        assertThat(response.uploadUrl()).startsWith(S3_BASE + "/");
        assertThat(response.publicUrl()).isEqualTo(CDN_BASE + "/" + response.key());
    }

    /** 서명 주소로 올리면 내용을 검사할 수 없고, 제출한 뒤에도 같은 주소로 덮어쓸 수 있다. */
    @ParameterizedTest
    @EnumSource(value = S3KeyType.class, names = {"recruitCore", "recruitMember", "recruitForm"})
    void presignedUpload_rejectsRecruitFiles(S3KeyType type) {
        assertThatThrownBy(() -> presign("a.pdf", "application/pdf", 10L, type))
                .isInstanceOfSatisfying(ResourceException.class, ex ->
                        assertThat(ex.getErrorCode()).isEqualTo(ResourceErrorCode.PRIVATE_FILE_PRESIGN_NOT_ALLOWED));
    }

    private PresignedUploadResponse presign(String name, String contentType, long size, S3KeyType type) {
        return resourceService.createPresignedUpload(
                null, new PresignedUploadRequest(name, contentType, size, type));
    }
}
