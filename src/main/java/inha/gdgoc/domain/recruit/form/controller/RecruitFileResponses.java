package inha.gdgoc.domain.recruit.form.controller;

import inha.gdgoc.domain.resource.service.S3Service.PrivateFile;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** 지원서 파일을 내려주는 응답. 개인정보라 어디에도 캐시하지 않는다. */
public final class RecruitFileResponses {

    private static final String CONTENT_TYPE_OPTIONS = "X-Content-Type-Options";

    private RecruitFileResponses() {
    }

    /** 지원자가 올린 파일이라 형식을 믿지 않는다. 주소를 직접 열어도 화면에 펼쳐지지 않고 내려받아진다. */
    public static ResponseEntity<Resource> original(PrivateFile file) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .header(CONTENT_TYPE_OPTIONS, "nosniff")
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().build().toString())
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .contentLength(file.size())
            .body(new InputStreamResource(file.content()));
    }

    public static ResponseEntity<byte[]> thumbnail(byte[] jpeg) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .contentType(MediaType.IMAGE_JPEG)
            .body(jpeg);
    }
}
