package inha.gdgoc.domain.recruit.form.enums;

import inha.gdgoc.domain.recruit.common.enums.RecruitType;

public enum RecruitDocumentKind {
    CORE_FORM,
    MEMBER_FORM,
    GUIDE;

    public static RecruitDocumentKind formOf(RecruitType recruitType) {
        return switch (recruitType) {
            case CORE -> CORE_FORM;
            case MEMBER -> MEMBER_FORM;
        };
    }
}
