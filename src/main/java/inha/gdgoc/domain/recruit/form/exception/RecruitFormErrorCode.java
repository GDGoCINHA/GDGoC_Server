package inha.gdgoc.domain.recruit.form.exception;

import inha.gdgoc.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum RecruitFormErrorCode implements ErrorCode {

    FORM_INVALID(HttpStatus.BAD_REQUEST, "지원서 양식이 올바르지 않습니다."),
    ANSWER_INVALID(HttpStatus.BAD_REQUEST, "지원서 답변이 올바르지 않습니다."),
    // 409 는 이미 「이미 지원함」으로 쓰인다. 화면이 둘을 가를 수 있게 다른 상태를 쓴다.
    FORM_CHANGED(HttpStatus.PRECONDITION_FAILED, "지원서 양식이 바뀌었습니다. 새로고침한 뒤 다시 확인해 주세요."),
    DOCUMENT_CONFLICT(HttpStatus.CONFLICT, "다른 운영진이 먼저 수정했습니다. 새로고침한 뒤 다시 수정해 주세요."),
    DOCUMENT_UNREADABLE(HttpStatus.INTERNAL_SERVER_ERROR, "저장된 모집 문서를 읽지 못했습니다.");

    private final HttpStatus status;
    private final String message;

    RecruitFormErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    @Override
    public HttpStatus getStatus() {
        return status;
    }

    @Override
    public String getMessage() {
        return message;
    }
}
