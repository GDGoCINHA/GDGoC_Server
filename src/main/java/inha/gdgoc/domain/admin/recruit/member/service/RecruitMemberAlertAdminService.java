package inha.gdgoc.domain.admin.recruit.member.service;

import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertOverviewResponse;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertOverviewResponse.AlertStats;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertOverviewResponse.SemesterStats;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertOverviewResponse.Setting;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertMailService;
import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertMailStats;
import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertService;
import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertSettingService;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 모집 알림 운영 화면에 필요한 현황을 한데 모은다. */
@Service
@RequiredArgsConstructor
public class RecruitMemberAlertAdminService {

    private final RecruitMemberAlertService alertService;
    private final RecruitMemberAlertMailService mailService;
    private final RecruitMemberAlertSettingService settingService;
    private final CurrentSemesterService currentSemesterService;

    @Transactional(readOnly = true)
    public RecruitMemberAlertOverviewResponse getOverview() {
        AdmissionSemester target = alertService.targetSemester();
        List<RecruitMemberAlertMailStats> stats = mailService.stats();

        List<SemesterStats> semesters = Stream
                .concat(Stream.of(target), stats.stream().map(RecruitMemberAlertMailStats::semester))
                .distinct()
                .sorted(Comparator.reverseOrder())
                .map(semester -> new SemesterStats(
                        semester,
                        semester.label(),
                        currentSemesterService.isClosed(semester),
                        alertStats(semester, stats)))
                .toList();

        return new RecruitMemberAlertOverviewResponse(
                target, alertService.availableType().orElse(null), settings(), semesters);
    }

    private List<Setting> settings() {
        return Arrays.stream(RecruitMemberAlertType.values())
                .map(type -> new Setting(type, settingService.isEnabled(type)))
                .toList();
    }

    /** 신청이 없는 종류도 0명으로 채운다. */
    private static List<AlertStats> alertStats(AdmissionSemester semester, List<RecruitMemberAlertMailStats> stats) {
        return Arrays.stream(RecruitMemberAlertType.values())
                .map(type -> stats.stream()
                        .filter(row -> row.semester() == semester && row.alertType() == type)
                        .findFirst()
                        .orElseGet(() -> RecruitMemberAlertMailStats.empty(semester, type)))
                .map(row -> new AlertStats(
                        row.alertType(),
                        row.requestedCount(),
                        row.unsentCount(),
                        row.pendingCount(),
                        row.sentCount(),
                        row.failedCount()))
                .toList();
    }
}
