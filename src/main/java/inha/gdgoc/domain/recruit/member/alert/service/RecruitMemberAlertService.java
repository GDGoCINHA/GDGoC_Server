package inha.gdgoc.domain.recruit.member.alert.service;

import static inha.gdgoc.domain.recruit.member.exception.RecruitMemberErrorCode.RECRUIT_MEMBER_ALERT_ALREADY_REQUESTED;
import static inha.gdgoc.domain.recruit.member.exception.RecruitMemberErrorCode.RECRUIT_MEMBER_ALERT_UNAVAILABLE;
import static inha.gdgoc.domain.recruit.member.exception.RecruitMemberErrorCode.RECRUIT_MEMBER_ALREADY_APPLIED;

import inha.gdgoc.domain.recruit.member.alert.dto.request.RecruitMemberAlertRequest;
import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlert;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertRepository;
import inha.gdgoc.domain.recruit.member.dto.response.RecruitMemberPeriodResponse;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.enums.RecruitMemberPeriodStatus;
import inha.gdgoc.domain.recruit.member.exception.RecruitMemberException;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.recruit.member.service.RecruitMemberPeriodService;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import inha.gdgoc.global.util.SemesterCalculator;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 부원 모집 알림 신청을 받는다. 메일 발송은 {@link RecruitMemberAlertMailService} 가 맡는다. */
@Service
@RequiredArgsConstructor
public class RecruitMemberAlertService {

    private final RecruitMemberAlertRepository alertRepository;
    private final RecruitMemberAlertSettingService settingService;
    private final RecruitMemberRepository recruitMemberRepository;
    private final RecruitMemberPeriodService periodService;
    private final CurrentSemesterService currentSemesterService;
    private final SemesterCalculator semesterCalculator;

    /** 지금 신청받는 알림. 모집 중이면 학번 발급, 아니면 모집 시작이다. 운영진이 닫아 두었으면 비어 있다. */
    @Transactional(readOnly = true)
    public Optional<RecruitMemberAlertType> availableType() {
        RecruitMemberAlertType type = periodService.getPeriodStatus() == RecruitMemberPeriodStatus.OPEN
                ? RecruitMemberAlertType.STUDENT_ID_ISSUED
                : RecruitMemberAlertType.RECRUITMENT_OPEN;
        return Optional.of(type).filter(settingService::isEnabled);
    }

    /** 중복은 같은 학기의 같은 알림 안에서만 본다. 모집 시작 알림을 받은 신입생도 학번 발급 알림을 신청할 수 있다. */
    @Transactional
    public void request(RecruitMemberAlertRequest request) {
        if (availableType().filter(type -> type == request.getAlertType()).isEmpty()) {
            throw new RecruitMemberException(RECRUIT_MEMBER_ALERT_UNAVAILABLE);
        }

        RecruitMemberAlert alert = request.toEntity(targetSemester());
        if (recruitMemberRepository.existsByPhoneNumberAndAdmissionSemester(
                alert.getPhoneNumber(), alert.getSemester())) {
            throw new RecruitMemberException(RECRUIT_MEMBER_ALREADY_APPLIED);
        }
        if (alertRepository.existsByPhoneNumberAndSemesterAndAlertType(
                alert.getPhoneNumber(), alert.getSemester(), alert.getAlertType())) {
            throw new RecruitMemberException(RECRUIT_MEMBER_ALERT_ALREADY_REQUESTED);
        }

        alertRepository.save(alert);
    }

    /**
     * 지금 신청하면 어느 학기 모집의 알림이 되는가. 발송 화면이 처음 고르는 학기도 이 값이다.
     *
     * <p>날짜만 보면 모집이 끝난 10월의 신청이 이미 끝난 2학기로 들어간다. 그래서 모집 기간도 함께 본다.
     */
    @Transactional(readOnly = true)
    public AdmissionSemester targetSemester() {
        AdmissionSemester byDate = currentSemesterService.upcomingRecruitment();
        RecruitMemberPeriodResponse period = periodService.getPeriod();
        AdmissionSemester ofPeriod = semesterCalculator.recruitmentOn(period.openAt());

        return switch (period.status()) {
            case BEFORE_OPEN -> later(byDate, ofPeriod);
            case OPEN -> byDate;
            case CLOSED -> later(byDate, ofPeriod.next().orElse(ofPeriod));
        };
    }

    private static AdmissionSemester later(AdmissionSemester a, AdmissionSemester b) {
        return a.isBefore(b) ? b : a;
    }
}
