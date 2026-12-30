package inha.gdgoc.domain.admin.recruit.member;

import static inha.gdgoc.domain.semester.SemesterFixtures.signIn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.admin.recruit.member.controller.RecruitMemberAlertAdminController;
import inha.gdgoc.domain.admin.recruit.member.dto.request.RecruitMemberAlertMailRetryRequest;
import inha.gdgoc.domain.admin.recruit.member.dto.request.RecruitMemberAlertMailSendRequest;
import inha.gdgoc.domain.admin.recruit.member.dto.request.RecruitMemberAlertSettingRequest;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertOverviewResponse.AlertStats;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertOverviewResponse.SemesterStats;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertSubscriberResponse;
import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlert;
import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlertMail;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertMailStatus;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertMailRepository;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertRepository;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.exception.SemesterErrorCode;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 모집 알림 운영 API. 신청자 개인정보를 다루므로 권한과 삭제 범위를 함께 본다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecruitMemberAlertAdminTest {

    private static final AdmissionSemester OLD = AdmissionSemester.Y26_2;
    private static final AdmissionSemester NEXT = AdmissionSemester.Y27_1;
    private static final RecruitMemberAlertType OPEN = RecruitMemberAlertType.RECRUITMENT_OPEN;
    private static final RecruitMemberAlertType STUDENT_ID = RecruitMemberAlertType.STUDENT_ID_ISSUED;

    @Autowired private MockMvc mockMvc;
    @Autowired private RecruitMemberAlertAdminController controller;
    @Autowired private RecruitMemberAlertRepository alertRepository;
    @Autowired private RecruitMemberAlertMailRepository mailRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        semesterRepository.saveAndFlush(Semester.start(OLD, Instant.parse("2026-08-01T00:00:00Z")));
        signIn(1L, UserRole.LEAD, TeamType.TECH);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 고른_학기와_종류의_신청자에게만_한_번씩_보낸다() {
        subscribe(NEXT, OPEN, "01000000001", "a@test.com");
        subscribe(NEXT, OPEN, "01000000002", "a@test.com");
        subscribe(NEXT, OPEN, "01000000003", "b@test.com");
        subscribe(NEXT, STUDENT_ID, "01000000001", "a@test.com");
        subscribe(OLD, OPEN, "01000000004", "old@test.com");

        assertThat(send(NEXT, OPEN)).isEqualTo(2);
        assertThat(send(NEXT, OPEN)).isZero();

        assertThat(mailRepository.findAll())
                .extracting(RecruitMemberAlertMail::getSemester,
                        RecruitMemberAlertMail::getAlertType, RecruitMemberAlertMail::getEmail)
                .containsExactlyInAnyOrder(tuple(NEXT, OPEN, "a@test.com"), tuple(NEXT, OPEN, "b@test.com"));

        // 같은 사람도 다른 종류의 알림은 따로 받는다.
        assertThat(send(NEXT, STUDENT_ID)).isEqualTo(1);
    }

    @Test
    void 학기와_종류별_현황을_준다() {
        List.of("a", "b", "c", "d").forEach(id -> subscribe(NEXT, OPEN, "0100000000" + id, id + "@test.com"));
        mail(NEXT, OPEN, "a@test.com", RecruitMemberAlertMailStatus.SENT);
        mail(NEXT, OPEN, "b@test.com", RecruitMemberAlertMailStatus.FAILED);
        mail(NEXT, OPEN, "c@test.com", RecruitMemberAlertMailStatus.PENDING);

        SemesterStats next = overview(NEXT);

        assertThat(next.label()).isEqualTo("2027-1");
        assertThat(next.closed()).isFalse();
        assertThat(next.alerts()).containsExactly(
                new AlertStats(OPEN, 4, 1, 1, 1, 1),
                new AlertStats(STUDENT_ID, 0, 0, 0, 0, 0));
    }

    @Test
    void 실패한_메일은_고른_대상만_다시_보낸다() {
        mail(NEXT, OPEN, "a@test.com", RecruitMemberAlertMailStatus.FAILED);
        mail(NEXT, STUDENT_ID, "a@test.com", RecruitMemberAlertMailStatus.FAILED);

        assertThat(controller.retryFailed(new RecruitMemberAlertMailRetryRequest(NEXT, OPEN))
                .getBody().data().retriedCount()).isEqualTo(1);
    }

    @Test
    void 지난_학기에는_보낼_수_없지만_신청자는_지울_수_있다() {
        subscribe(AdmissionSemester.Y26_1, STUDENT_ID, "01000000001", "a@test.com");

        assertThatThrownBy(() -> send(AdmissionSemester.Y26_1, STUDENT_ID))
                .hasFieldOrPropertyWithValue("errorCode", SemesterErrorCode.SEMESTER_CLOSED);
        assertThat(controller.deleteAllSubscribers(AdmissionSemester.Y26_1, STUDENT_ID)
                .getBody().data().deletedCount()).isEqualTo(1);
    }

    @Test
    void 신청을_지우면_발송_기록도_지운다() {
        Long target = subscribe(NEXT, OPEN, "01000000001", "a@test.com");
        subscribe(NEXT, STUDENT_ID, "01000000001", "a@test.com");
        mail(NEXT, OPEN, "a@test.com", RecruitMemberAlertMailStatus.PENDING);
        mail(NEXT, STUDENT_ID, "a@test.com", RecruitMemberAlertMailStatus.SENT);

        assertThat(controller.deleteSubscribers(List.of(target)).getBody().data().deletedCount()).isEqualTo(1);

        entityManager.clear();
        assertThat(alertRepository.findAll()).extracting(RecruitMemberAlert::getAlertType).containsExactly(STUDENT_ID);
        assertThat(mailRepository.findAll())
                .extracting(RecruitMemberAlertMail::getAlertType).containsExactly(STUDENT_ID);
    }

    @Test
    void 같은_이메일의_신청이_남아_있으면_발송_기록을_둔다() {
        Long target = subscribe(NEXT, OPEN, "01000000001", "a@test.com");
        subscribe(NEXT, OPEN, "01000000002", "a@test.com");
        mail(NEXT, OPEN, "a@test.com", RecruitMemberAlertMailStatus.SENT);

        controller.deleteSubscribers(List.of(target));

        entityManager.clear();
        assertThat(mailRepository.findAll()).hasSize(1);
    }

    @Test
    void 전체_삭제는_고른_학기와_종류만_지운다() {
        subscribe(NEXT, OPEN, "01000000001", "a@test.com");
        subscribe(NEXT, OPEN, "01000000002", "b@test.com");
        subscribe(NEXT, STUDENT_ID, "01000000001", "a@test.com");
        subscribe(OLD, OPEN, "01000000001", "a@test.com");
        mail(NEXT, OPEN, "a@test.com", RecruitMemberAlertMailStatus.SENT);
        mail(OLD, OPEN, "a@test.com", RecruitMemberAlertMailStatus.SENT);

        assertThat(controller.deleteAllSubscribers(NEXT, OPEN).getBody().data().deletedCount()).isEqualTo(2);

        entityManager.clear();
        assertThat(alertRepository.findAll())
                .extracting(RecruitMemberAlert::getSemester, RecruitMemberAlert::getAlertType)
                .containsExactlyInAnyOrder(tuple(NEXT, STUDENT_ID), tuple(OLD, OPEN));
        assertThat(mailRepository.findAll()).extracting(RecruitMemberAlertMail::getSemester).containsExactly(OLD);
    }

    @Test
    void 신청자마다_발송_상태를_보여준다() {
        subscribe(NEXT, OPEN, "01000000001", "a@test.com");
        subscribe(NEXT, OPEN, "01000000002", "b@test.com");
        mail(NEXT, OPEN, "a@test.com", RecruitMemberAlertMailStatus.SENT);

        assertThat(controller.getSubscribers(NEXT, OPEN, 0, 20).getBody().data())
                .extracting(RecruitMemberAlertSubscriberResponse::email, RecruitMemberAlertSubscriberResponse::mailStatus)
                .containsExactly(tuple("b@test.com", null), tuple("a@test.com", RecruitMemberAlertMailStatus.SENT));
    }

    @Test
    void 빈_선택으로는_지울_수_없다() {
        assertThatThrownBy(() -> controller.deleteSubscribers(List.of()))
                .isInstanceOf(ConstraintViolationException.class);
    }

    /** 테스트 설정의 모집 기간은 끝나 있어 모집 시작 알림을 받는 상태다. */
    @Test
    void 끄면_로그인_없이_보는_신청_창구에서_사라진다() throws Exception {
        controller.updateSetting(OPEN, new RecruitMemberAlertSettingRequest(true));
        SecurityContextHolder.clearContext();
        mockMvc.perform(get("/api/v1/recruit/member/alert"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alertType").value("RECRUITMENT_OPEN"));

        signIn(1L, UserRole.CORE, TeamType.HR);
        controller.updateSetting(OPEN, new RecruitMemberAlertSettingRequest(false));
        SecurityContextHolder.clearContext();
        mockMvc.perform(get("/api/v1/recruit/member/alert"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alertType").doesNotExist());
    }

    @Test
    void 신청자_관리와_발송은_LEAD_이상과_HR_CORE_만_한다() {
        List<ThrowingCallable> guarded = List.of(
                () -> controller.getSubscribers(NEXT, OPEN, 0, 20),
                () -> controller.deleteSubscribers(List.of(1L)),
                () -> controller.deleteAllSubscribers(NEXT, OPEN),
                () -> controller.updateSetting(OPEN, new RecruitMemberAlertSettingRequest(true)),
                () -> controller.retryFailed(new RecruitMemberAlertMailRetryRequest(NEXT, OPEN)),
                () -> send(NEXT, OPEN));

        signIn(2L, UserRole.CORE, TeamType.TECH);
        assertThat(controller.getOverview().getStatusCode().is2xxSuccessful()).isTrue();
        guarded.forEach(call -> assertThatThrownBy(call).isInstanceOf(AccessDeniedException.class));

        signIn(3L, UserRole.MEMBER, null);
        Stream.concat(guarded.stream(), Stream.<ThrowingCallable>of(controller::getOverview))
                .forEach(call -> assertThatThrownBy(call).isInstanceOf(AccessDeniedException.class));

        signIn(4L, UserRole.CORE, TeamType.HR);
        assertThat(controller.getSubscribers(NEXT, OPEN, 0, 20).getBody().data()).isEmpty();
    }

    private int send(AdmissionSemester semester, RecruitMemberAlertType type) {
        return controller.send(new RecruitMemberAlertMailSendRequest(semester, type, "제목", "본문"))
                .getBody().data().enqueuedCount();
    }

    private SemesterStats overview(AdmissionSemester semester) {
        return controller.getOverview().getBody().data().semesters().stream()
                .filter(row -> row.semester() == semester).findFirst().orElseThrow();
    }

    private Long subscribe(AdmissionSemester semester, RecruitMemberAlertType type, String phone, String email) {
        return alertRepository.saveAndFlush(RecruitMemberAlert.builder()
                .name("홍길동").phoneNumber(phone).email(email)
                .privacyAgreement(true).alertAgreement(true)
                .semester(semester).alertType(type).build()).getId();
    }

    private void mail(
            AdmissionSemester semester, RecruitMemberAlertType type, String email, RecruitMemberAlertMailStatus status) {
        mailRepository.saveAndFlush(RecruitMemberAlertMail.builder()
                .semester(semester).alertType(type).email(email).subject("제목").body("본문")
                .status(status).attemptCount(0).nextAttemptAt(Instant.now()).build());
    }
}
