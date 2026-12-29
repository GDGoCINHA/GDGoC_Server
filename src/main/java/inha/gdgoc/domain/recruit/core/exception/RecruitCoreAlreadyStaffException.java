package inha.gdgoc.domain.recruit.core.exception;

import lombok.Getter;

/** 이미 운영진인 사람이 운영진 모집에 지원했다. */
@Getter
public class RecruitCoreAlreadyStaffException extends RuntimeException {

    private final RecruitCoreApplicationErrorCode errorCode = RecruitCoreApplicationErrorCode.ALREADY_STAFF;

    public RecruitCoreAlreadyStaffException() {
        super(RecruitCoreApplicationErrorCode.ALREADY_STAFF.getMessage());
    }
}
