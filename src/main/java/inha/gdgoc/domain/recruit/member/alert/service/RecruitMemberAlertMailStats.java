package inha.gdgoc.domain.recruit.member.alert.service;

import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;

/** 한 학기·한 종류의 신청자와 발송 현황. 같은 이메일은 한 명으로 센다. */
public record RecruitMemberAlertMailStats(
        AdmissionSemester semester,
        RecruitMemberAlertType alertType,
        int requestedCount,
        int unsentCount,
        int pendingCount,
        int sentCount,
        int failedCount
) {
    public static RecruitMemberAlertMailStats empty(AdmissionSemester semester, RecruitMemberAlertType alertType) {
        return new RecruitMemberAlertMailStats(semester, alertType, 0, 0, 0, 0, 0);
    }
}
