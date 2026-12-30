package inha.gdgoc.domain.recruit.member.alert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import inha.gdgoc.domain.recruit.member.alert.dto.request.RecruitMemberAlertRequest;
import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlert;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertRepository;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.exception.RecruitMemberErrorCode;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.recruit.member.service.RecruitMemberPeriodService;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.enums.SemesterStatus;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import inha.gdgoc.global.util.SemesterCalculator;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class RecruitMemberAlertServiceTest {

    private static final String AUTUMN_OPEN = "2026-08-17T00:00:00+09:00";
    private static final String AUTUMN_CLOSE = "2026-09-09T23:59:59+09:00";

    private final RecruitMemberAlertRepository alertRepository = mock(RecruitMemberAlertRepository.class);
    private final RecruitMemberRepository memberRepository = mock(RecruitMemberRepository.class);
    private final SemesterRepository semesterRepository = mock(SemesterRepository.class);
    private final RecruitMemberAlertSettingService settingService = mock(RecruitMemberAlertSettingService.class);

    @BeforeEach
    void setUp() {
        when(settingService.isEnabled(any())).thenReturn(true);
        activeSemester(AdmissionSemester.Y26_2);
    }

    @ParameterizedTest(name = "{0}: {3}")
    @CsvSource({
        // 시작 전에는 열릴 모집의 학기다.
        "2026-08-01T00:00:00+09:00, 2026-08-17T00:00:00+09:00, 2026-09-09T23:59:59+09:00, Y26_2",
        "2026-11-20T00:00:00+09:00, 2027-02-20T00:00:00+09:00, 2027-03-10T23:59:59+09:00, Y27_1",
        // 모집 중에는 그 모집의 학기다.
        "2026-09-01T00:00:00+09:00, 2026-08-17T00:00:00+09:00, 2026-09-09T23:59:59+09:00, Y26_2",
        // 마감 뒤에는 다음 모집이다. 날짜로만 정하면 10월 신청이 이미 끝난 Y26_2 로 들어간다.
        "2026-10-05T00:00:00+09:00, 2026-08-17T00:00:00+09:00, 2026-09-09T23:59:59+09:00, Y27_1",
        "2026-12-30T00:00:00+09:00, 2026-08-17T00:00:00+09:00, 2026-09-09T23:59:59+09:00, Y27_1",
        "2027-04-05T00:00:00+09:00, 2027-02-20T00:00:00+09:00, 2027-03-10T23:59:59+09:00, Y27_2"
    })
    void 신청이_기다리는_학기를_모집_기간으로_정한다(
            String now, String openAt, String closeAt, AdmissionSemester expected) {
        assertThat(serviceAt(now, openAt, closeAt).targetSemester()).isEqualTo(expected);
    }

    @Test
    void 학기를_먼저_전환했으면_그_학기를_쓴다() {
        activeSemester(AdmissionSemester.Y27_1);

        assertThat(serviceAt("2026-11-20T00:00:00+09:00", AUTUMN_OPEN, AUTUMN_CLOSE).targetSemester())
                .isEqualTo(AdmissionSemester.Y27_1);
    }

    @ParameterizedTest
    @CsvSource({
        "2026-08-01T00:00:00+09:00, RECRUITMENT_OPEN",
        "2026-09-01T00:00:00+09:00, STUDENT_ID_ISSUED",
        "2026-10-05T00:00:00+09:00, RECRUITMENT_OPEN"
    })
    void 모집_상태가_신청받을_알림을_정한다(String now, RecruitMemberAlertType expected) {
        assertThat(serviceAt(now, AUTUMN_OPEN, AUTUMN_CLOSE).availableType()).contains(expected);
    }

    @Test
    void 운영진이_끄면_신청을_받지_않는다() {
        when(settingService.isEnabled(RecruitMemberAlertType.STUDENT_ID_ISSUED)).thenReturn(false);
        RecruitMemberAlertService service = serviceAt("2026-09-01T00:00:00+09:00", AUTUMN_OPEN, AUTUMN_CLOSE);

        assertThat(service.availableType()).isEmpty();
        assertRejected(service, RecruitMemberAlertType.STUDENT_ID_ISSUED,
                RecruitMemberErrorCode.RECRUIT_MEMBER_ALERT_UNAVAILABLE);
    }

    @Test
    void 모집_중에는_모집_시작_알림을_받지_않는다() {
        assertRejected(
                serviceAt("2026-09-01T00:00:00+09:00", AUTUMN_OPEN, AUTUMN_CLOSE),
                RecruitMemberAlertType.RECRUITMENT_OPEN,
                RecruitMemberErrorCode.RECRUIT_MEMBER_ALERT_UNAVAILABLE);
    }

    @Test
    void 같은_알림은_한_번만_받는다() {
        when(alertRepository.existsByPhoneNumberAndSemesterAndAlertType(
                "01012345678", AdmissionSemester.Y26_2, RecruitMemberAlertType.STUDENT_ID_ISSUED))
                .thenReturn(true);

        assertRejected(
                serviceAt("2026-09-01T00:00:00+09:00", AUTUMN_OPEN, AUTUMN_CLOSE),
                RecruitMemberAlertType.STUDENT_ID_ISSUED,
                RecruitMemberErrorCode.RECRUIT_MEMBER_ALERT_ALREADY_REQUESTED);
    }

    @Test
    void 이미_지원했으면_받지_않는다() {
        when(memberRepository.existsByPhoneNumberAndAdmissionSemester("01012345678", AdmissionSemester.Y26_2))
                .thenReturn(true);

        assertRejected(
                serviceAt("2026-09-01T00:00:00+09:00", AUTUMN_OPEN, AUTUMN_CLOSE),
                RecruitMemberAlertType.STUDENT_ID_ISSUED,
                RecruitMemberErrorCode.RECRUIT_MEMBER_ALREADY_APPLIED);
    }

    @Test
    void 종류와_다음_모집_학기를_함께_저장한다() {
        serviceAt("2026-12-30T00:00:00+09:00", AUTUMN_OPEN, AUTUMN_CLOSE)
                .request(request(RecruitMemberAlertType.RECRUITMENT_OPEN));

        ArgumentCaptor<RecruitMemberAlert> saved = ArgumentCaptor.forClass(RecruitMemberAlert.class);
        verify(alertRepository).save(saved.capture());
        assertThat(saved.getValue().getAlertType()).isEqualTo(RecruitMemberAlertType.RECRUITMENT_OPEN);
        assertThat(saved.getValue().getSemester()).isEqualTo(AdmissionSemester.Y27_1);
        assertThat(saved.getValue().getPhoneNumber()).isEqualTo("01012345678");
        assertThat(saved.getValue().getEmail()).isEqualTo("hong@inha.edu");
    }

    private void assertRejected(
            RecruitMemberAlertService service, RecruitMemberAlertType type, RecruitMemberErrorCode code) {
        assertThatThrownBy(() -> service.request(request(type))).hasFieldOrPropertyWithValue("errorCode", code);
        verify(alertRepository, never()).save(any());
    }

    private void activeSemester(AdmissionSemester semester) {
        when(semesterRepository.findByStatus(SemesterStatus.ACTIVE))
                .thenReturn(Optional.of(Semester.start(semester, OffsetDateTime.parse(AUTUMN_OPEN).toInstant())));
    }

    private RecruitMemberAlertService serviceAt(String now, String openAt, String closeAt) {
        Clock clock = Clock.fixed(OffsetDateTime.parse(now).toInstant(), ZoneId.of("Asia/Seoul"));
        SemesterCalculator calculator = new SemesterCalculator(clock);
        return new RecruitMemberAlertService(
                alertRepository,
                settingService,
                memberRepository,
                new RecruitMemberPeriodService(
                        OffsetDateTime.parse(openAt).toInstant(), OffsetDateTime.parse(closeAt).toInstant(), clock),
                new CurrentSemesterService(semesterRepository, calculator),
                calculator);
    }

    private static RecruitMemberAlertRequest request(RecruitMemberAlertType type) {
        RecruitMemberAlertRequest request = new RecruitMemberAlertRequest();
        request.setAlertType(type);
        request.setName("홍길동");
        request.setPhoneNumber("010-1234-5678");
        request.setEmail(" Hong@inha.edu ");
        request.setPrivacyAgreement(true);
        request.setAlertAgreement(true);
        return request;
    }
}
