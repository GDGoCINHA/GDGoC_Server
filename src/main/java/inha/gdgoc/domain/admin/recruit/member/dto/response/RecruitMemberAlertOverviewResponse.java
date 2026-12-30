package inha.gdgoc.domain.admin.recruit.member.dto.response;

import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import java.util.List;

/**
 * 모집 알림 운영 화면의 현황.
 *
 * @param targetSemester 지금 신청하면 들어가는 학기. 화면이 처음 고르는 학기다
 * @param availableType 방문자가 지금 신청할 수 있는 알림. 없으면 신청을 받지 않는다
 * @param semesters 고를 수 있는 학기. 최근 학기부터이고 targetSemester 를 항상 포함한다
 */
public record RecruitMemberAlertOverviewResponse(
        AdmissionSemester targetSemester,
        RecruitMemberAlertType availableType,
        List<Setting> settings,
        List<SemesterStats> semesters
) {
    public record Setting(RecruitMemberAlertType alertType, boolean enabled) {
    }

    /** @param closed 지난 학기라 현황만 볼 수 있고 보낼 수 없다 */
    public record SemesterStats(AdmissionSemester semester, String label, boolean closed, List<AlertStats> alerts) {
    }

    public record AlertStats(
            RecruitMemberAlertType alertType,
            int requestedCount,
            int unsentCount,
            int pendingCount,
            int sentCount,
            int failedCount
    ) {
    }
}
