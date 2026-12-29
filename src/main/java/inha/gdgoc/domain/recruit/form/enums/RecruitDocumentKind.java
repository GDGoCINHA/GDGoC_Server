package inha.gdgoc.domain.recruit.form.enums;

import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.user.enums.TeamType;

public enum RecruitDocumentKind {
    CORE_FORM,
    MEMBER_FORM,
    GUIDE,
    /** 팀마다 따로 저장한다. 여러 팀의 리드가 동시에 고쳐도 서로 부딪히지 않는다. */
    CORE_HQ,
    CORE_HR,
    CORE_PR_DESIGN,
    CORE_TECH,
    CORE_BD;

    public static RecruitDocumentKind formOf(RecruitType recruitType) {
        return switch (recruitType) {
            case CORE -> CORE_FORM;
            case MEMBER -> MEMBER_FORM;
        };
    }

    public static RecruitDocumentKind formOf(TeamType team) {
        return switch (team) {
            case HQ -> CORE_HQ;
            case HR -> CORE_HR;
            case PR_DESIGN -> CORE_PR_DESIGN;
            case TECH -> CORE_TECH;
            case BD -> CORE_BD;
        };
    }
}
