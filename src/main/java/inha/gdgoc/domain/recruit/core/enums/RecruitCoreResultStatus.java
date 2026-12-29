package inha.gdgoc.domain.recruit.core.enums;

import java.util.List;

public enum RecruitCoreResultStatus {
    SUBMITTED,
    IN_REVIEW,
    /** 서류를 통과해 면접을 진행하는 중. */
    INTERVIEW,
    ACCEPTED,
    REJECTED;

    public static final List<RecruitCoreResultStatus> UNDECIDED = List.of(SUBMITTED, IN_REVIEW, INTERVIEW);

    public boolean isDecided() {
        return !UNDECIDED.contains(this);
    }
}
