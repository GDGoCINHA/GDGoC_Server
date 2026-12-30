package inha.gdgoc.domain.recruit.member.exception;

import inha.gdgoc.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@RequiredArgsConstructor
public enum RecruitMemberErrorCode implements ErrorCode {

    // 403 FORBIDDEN — 코어의 RECRUITMENT_NOT_OPEN·RECRUITMENT_CLOSED 와 같은 상태다.
    RECRUIT_MEMBER_NOT_OPEN(HttpStatus.FORBIDDEN, "부원 모집 기간이 아직 시작되지 않았습니다."),
    RECRUIT_MEMBER_CLOSED(HttpStatus.FORBIDDEN, "부원 모집 기간이 종료되었습니다."),

    // 400 BAD REQUEST
    RECRUIT_MEMBER_INVALID_EMAIL_DOMAIN(HttpStatus.BAD_REQUEST, "인하대학교(@inha.edu) 이메일로만 지원할 수 있습니다."),

    // 409 CONFLICT
    RECRUIT_MEMBER_ALREADY_APPLIED(HttpStatus.CONFLICT, "이미 지원을 완료하였습니다."),
    RECRUIT_MEMBER_ALERT_ALREADY_REQUESTED(HttpStatus.CONFLICT, "이미 신청한 알림입니다."),
    RECRUIT_MEMBER_ALERT_UNAVAILABLE(
            HttpStatus.CONFLICT, "지금은 신청할 수 없는 알림입니다. 지원 페이지에서 다시 확인해 주세요."),
    RECRUIT_MEMBER_ALREADY_STAFF(HttpStatus.CONFLICT, "이미 운영진이라 부원으로 지원할 수 없습니다."),

    // 404 NOT FOUND
    RECRUIT_MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "해당 멤버를 찾을 수 없습니다.");

    private final HttpStatus status;
    private final String message;

    @Override
    public HttpStatus getStatus() {
        return status;
    }

    @Override
    public String getMessage() {
        return message;
    }
}
