package inha.gdgoc.domain.resource.dto.response;

import inha.gdgoc.domain.resource.service.S3Service.PresignedUpload;

/** @param publicUrl 업로드한 뒤 읽을 주소. 지원서처럼 공개하지 않는 용도면 null */
public record PresignedUploadResponse(
    String key,
    String uploadUrl,
    String publicUrl
) {

    public static PresignedUploadResponse from(PresignedUpload upload) {
        return new PresignedUploadResponse(upload.key(), upload.uploadUrl(), upload.publicUrl());
    }
}
