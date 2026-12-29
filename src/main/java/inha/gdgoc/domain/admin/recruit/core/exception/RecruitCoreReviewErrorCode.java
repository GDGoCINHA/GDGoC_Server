package inha.gdgoc.domain.admin.recruit.core.exception;

import inha.gdgoc.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum RecruitCoreReviewErrorCode implements ErrorCode {

    OWN_APPLICATION(HttpStatus.FORBIDDEN, "본인의 지원서는 심사할 수 없습니다. 내 정보에서 확인해 주세요."),
    NOT_INTERVIEWER(HttpStatus.FORBIDDEN, "이 지원자의 면접관만 투표할 수 있습니다."),
    NOT_AUTHOR(HttpStatus.FORBIDDEN, "작성한 사람만 수정하거나 삭제할 수 있습니다."),
    ALREADY_DECIDED(HttpStatus.CONFLICT, "이미 처리된 지원서입니다."),
    ALREADY_INTERVIEWING(HttpStatus.CONFLICT, "이미 면접을 진행하고 있습니다."),
    NOT_INTERVIEWING(HttpStatus.CONFLICT, "면접 진행 중인 지원서가 아닙니다."),
    APPLICANT_WITHDRAWN(HttpStatus.CONFLICT, "탈퇴한 지원자라 합격 처리할 수 없습니다."),
    NOT_ENOUGH_APPROVALS(HttpStatus.CONFLICT, "면접관의 동의가 모자라 합격 처리할 수 없습니다."),
    ENOUGH_APPROVALS(HttpStatus.CONFLICT, "합격에 필요한 동의가 모여 불합격 처리할 수 없습니다."),
    INTERVIEWER_VOTED(HttpStatus.CONFLICT, "이미 투표한 면접관은 뺄 수 없습니다."),
    TOO_MANY_INTERVIEWERS(HttpStatus.CONFLICT, "면접관 자리가 이미 찼습니다. 새로고침한 뒤 다시 확인해 주세요."),
    INVALID_INTERVIEWER(HttpStatus.BAD_REQUEST, "면접관은 지원자 본인을 뺀 LEAD 이상이어야 합니다."),
    INVALID_QUESTION(HttpStatus.BAD_REQUEST, "질문은 면접 질문과 답변에만 적습니다.");

    private final HttpStatus status;
    private final String message;

    RecruitCoreReviewErrorCode(HttpStatus status, String message) {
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
