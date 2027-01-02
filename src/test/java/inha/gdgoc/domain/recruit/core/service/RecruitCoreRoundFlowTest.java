package inha.gdgoc.domain.recruit.core.service;

import static inha.gdgoc.domain.semester.SemesterFixtures.approvals;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreApplicationAcceptRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreApplicationRejectRequest;
import inha.gdgoc.domain.admin.recruit.core.service.RecruitCoreAdminService;
import inha.gdgoc.domain.recruit.core.config.RecruitCoreSessionResolver;
import inha.gdgoc.domain.recruit.core.dto.request.RecruitCoreApplicationCreateRequest;
import inha.gdgoc.domain.recruit.core.dto.request.RecruitCoreApplicationCreateRequest.RecruitCoreApplicationSnapshotRequest;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreApplicantDetailResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreMyApplicationResponse;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.exception.RecruitCoreAlreadyAppliedException;
import inha.gdgoc.domain.recruit.core.exception.RecruitCoreAlreadyStaffException;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreInterviewerRepository;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreRoundRepository;
import inha.gdgoc.domain.recruit.form.service.RecruitDocumentService;
import inha.gdgoc.domain.resource.enums.S3KeyType;
import inha.gdgoc.domain.recruit.form.service.RecruitFileService;
import inha.gdgoc.domain.resource.service.S3Service;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.util.MajorNormalizer;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영진 모집 회차와 차수에 따라 지원·재지원·조회가 어떻게 되는지 실제 저장까지 거쳐 검증한다.
 *
 * <p>회차를 날짜로 정하던 때는 27-1 지원서가 2026-2 로 저장됐고, 해가 바뀌면 그 지원서가 보이지 않으면서
 * 중복 지원이 열렸다. 불합격한 지원서가 재지원 뒤에도 그대로 남는지도 여기서 지킨다.
 */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class RecruitCoreRoundFlowTest {

    private static final Instant SEPTEMBER = Instant.parse("2026-09-01T00:00:00Z");
    private static final Instant DECEMBER = Instant.parse("2026-12-28T00:00:00Z");
    private static final Instant JANUARY = Instant.parse("2027-01-02T00:00:00Z");

    @Autowired
    private RecruitCoreApplicationRepository repository;

    @Autowired
    private RecruitCoreRoundRepository roundRepository;

    @Autowired
    private RecruitCoreRoundService roundService;

    @Autowired
    private RecruitCoreAdminService adminService;

    @Autowired
    private RecruitCoreInterviewerRepository interviewerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MajorNormalizer majorNormalizer;

    @Autowired
    private EntityManager entityManager;

    // 상세 조회가 첨부 파일 주소에 서명한다. 실제 빈을 쓰면 AWS 자격 증명이 없는 CI 에서 실패한다.
    @MockitoBean
    private S3Service s3Service;

    private User applicant;
    private Long reviewerId;

    @BeforeEach
    void setUp() {
        applicant = userRepository.save(user("applicant", UserRole.MEMBER));
        reviewerId = userRepository.save(user("reviewer", UserRole.LEAD)).getId();
        roundService.change("2027-1", 1, reviewerId);
    }

    @Test
    void 십이월에_낸_지원서도_지정한_회차로_저장되고_해가_바뀌어도_보인다() {
        Long id = submitAt(DECEMBER);

        assertThat(find(id).getSession()).isEqualTo("2027-1");
        assertThat(serviceAt(JANUARY).getMyApplication(applicant.getId()).applicationId()).isEqualTo(id);
    }

    @Test
    void 해가_바뀌어도_이미_지원한_사람은_다시_지원할_수_없다() {
        submitAt(DECEMBER);

        assertThat(serviceAt(JANUARY).checkEligibility(applicant.getId()).eligible()).isFalse();
        assertThatThrownBy(() -> submitAt(JANUARY)).isInstanceOf(RecruitCoreAlreadyAppliedException.class);
    }

    @Test
    void 지난_회차에_지원했던_사람도_이번_회차에_지원할_수_있다() {
        roundService.change("2026-2", 1, reviewerId);
        submitAt(SEPTEMBER);
        roundService.change("2027-1", 1, reviewerId);

        assertThat(serviceAt(DECEMBER).checkEligibility(applicant.getId()).eligible()).isTrue();
    }

    @Test
    void 지정한_회차가_없으면_날짜로_정한다() {
        roundRepository.deleteAll();

        assertThat(serviceAt(DECEMBER).getPeriod().session()).isEqualTo("2026-2");
        assertThat(serviceAt(JANUARY).getPeriod().session()).isEqualTo("2027-1");
        assertThat(serviceAt(JANUARY).getPeriod().round()).isEqualTo(1);
    }

    @Test
    void 불합격해도_같은_차수에는_다시_지원할_수_없다() {
        reject(submitAt(DECEMBER));

        assertThatThrownBy(() -> submitAt(DECEMBER)).isInstanceOf(RecruitCoreAlreadyAppliedException.class);
    }

    @Test
    void 심사_중이거나_합격한_사람은_다음_차수에_지원할_수_없다() {
        Long id = submitAt(DECEMBER);
        roundService.change("2027-1", 2, reviewerId);
        assertThat(serviceAt(JANUARY).checkEligibility(applicant.getId()).eligible()).isFalse();

        accept(id);
        assertThat(serviceAt(JANUARY).checkEligibility(applicant.getId()).eligible()).isFalse();
    }

    @Test
    void 재지원하고_합격해도_불합격한_지원서는_그대로_남는다() {
        Long firstId = submitAt(DECEMBER);
        reject(firstId);
        Snapshot before = snapshot(firstId);

        roundService.change("2027-1", 2, reviewerId);
        Long secondId = submitAt(JANUARY);
        accept(secondId);

        assertThat(secondId).isNotEqualTo(firstId);
        assertThat(snapshot(firstId)).isEqualTo(before);
        assertThat(before.status()).isEqualTo(RecruitCoreResultStatus.REJECTED);
        assertThat(before.note()).isEqualTo("1차 심사 메모");
        assertThat(find(secondId).getResultStatus()).isEqualTo(RecruitCoreResultStatus.ACCEPTED);
        assertThatThrownBy(() -> adminService.accept(
                firstId, reviewerId, new RecruitCoreApplicationAcceptRequest("합격 메모", true)))
            .isInstanceOf(BusinessException.class);
    }

    @Test
    void 지원자는_모든_차수의_지원서를_최신순으로_본다() {
        Long firstId = submitAt(DECEMBER);
        reject(firstId);
        roundService.change("2027-1", 2, reviewerId);
        Long secondId = submitAt(JANUARY);

        RecruitCoreApplicationService service = serviceAt(JANUARY);
        assertThat(service.getMyApplications(applicant.getId()))
            .extracting(RecruitCoreMyApplicationResponse::applicationId)
            .containsExactly(secondId, firstId);
        assertThat(service.getMyApplication(applicant.getId()).applicationId()).isEqualTo(secondId);
        // 불합격한 지원서도 본인이 열 수 있지만 심사 메모는 실리지 않는다.
        assertThat(service.getApplicantDetailForViewer(firstId, applicant.getId(), UserRole.MEMBER).review()).isNull();
    }

    @Test
    void 심사자는_차수로_거르고_상세에서_앞_차수_지원서를_찾는다() {
        Long firstId = submitAt(DECEMBER);
        reject(firstId);
        roundService.change("2027-1", 2, reviewerId);
        Long secondId = submitAt(JANUARY);

        assertThat(idsOf(1)).containsExactly(firstId);
        assertThat(idsOf(2)).containsExactly(secondId);
        assertThat(idsOf(null)).containsExactlyInAnyOrder(firstId, secondId);

        RecruitCoreApplicantDetailResponse second = adminService.getApplicationDetail(secondId, reviewerId);
        assertThat(second.previousApplications()).singleElement().satisfies(previous -> {
            assertThat(previous.applicationId()).isEqualTo(firstId);
            assertThat(previous.round()).isEqualTo(1);
            assertThat(previous.resultStatus()).isEqualTo(RecruitCoreResultStatus.REJECTED);
        });
        assertThat(adminService.getApplicationDetail(firstId, reviewerId).previousApplications()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"CORE", "LEAD", "ORGANIZER"})
    void 이미_운영진이면_다음_학기_모집에도_지원할_수_없다(UserRole role) {
        applicant.changeRole(role);

        assertThat(serviceAt(DECEMBER).checkEligibility(applicant.getId()).reason()).isEqualTo("ALREADY_STAFF");
        assertThatThrownBy(() -> serviceAt(DECEMBER).prefill(applicant.getId()))
            .isInstanceOf(RecruitCoreAlreadyStaffException.class);
        assertThatThrownBy(() -> submitAt(DECEMBER)).isInstanceOf(RecruitCoreAlreadyStaffException.class);
        assertThat(repository.count()).isZero();
    }

    @Test
    void 합격_처리하면_이전_역할과_팀이_지원서에_남는다() {
        Long id = submitAt(DECEMBER);
        applicant.changeRole(UserRole.CORE);
        applicant.changeTeam(TeamType.HR);

        accept(id);

        RecruitCoreApplication application = find(id);
        assertThat(application.getRoleBefore()).isEqualTo(UserRole.CORE);
        assertThat(application.getTeamBefore()).isEqualTo(TeamType.HR);
        assertThat(application.getUser().getTeam()).isEqualTo(TeamType.TECH);
    }

    private static User user(String subject, UserRole role) {
        return User.builder()
            .name("홍길동")
            .oauthSubject("recruit-core-round-flow-" + subject)
            .major("컴퓨터공학과")
            .studentId("12200001")
            .phoneNumber("01000000001")
            .email(subject + "@inha.edu")
            .userRole(role)
            .build();
    }

    private RecruitCoreApplicationService serviceAt(Instant now) {
        Clock clock = Clock.fixed(now, ZoneId.of("Asia/Seoul"));
        return new RecruitCoreApplicationService(
            repository,
            userRepository,
            new RecruitCoreSessionResolver(roundRepository, clock),
            majorNormalizer,
            new RecruitFileService(s3Service),
            recruitDocumentService,
            Instant.parse("2026-08-01T00:00:00Z"),
            Instant.parse("2027-02-28T00:00:00Z"),
            clock);
    }

    @Autowired
    private RecruitDocumentService recruitDocumentService;

    private Long submitAt(Instant now) {
        String fileKey = S3KeyType.recruitCore.prefixOf(applicant.getId()) + "resume.pdf";
        return serviceAt(now).submit(applicant.getId(), new RecruitCoreApplicationCreateRequest(
            new RecruitCoreApplicationSnapshotRequest(
                "홍길동", "12200001", "01000000001", "컴퓨터공학과", "hong@inha.edu"),
            "TECH", "motivation", "wish", "strengths", "pledge", List.of(fileKey), null, null, null, null)).applicationId();
    }

    private void reject(Long id) {
        adminService.reject(id, reviewerId, new RecruitCoreApplicationRejectRequest("1차 심사 메모"));
    }

    /** 서류를 통과시키고 필요한 동의를 채운 뒤 합격 처리한다. */
    private void accept(Long id) {
        repository.findById(id).orElseThrow().passDocument(reviewerId, "서류 메모", JANUARY);
        interviewerRepository.saveAll(approvals(id));
        adminService.accept(id, reviewerId, new RecruitCoreApplicationAcceptRequest("합격 메모", true));
    }

    private List<Long> idsOf(Integer round) {
        return adminService.searchApplications("2027-1", round, null, null, PageRequest.of(0, 20))
            .map(RecruitCoreApplication::getId)
            .getContent();
    }

    /** 영속성 컨텍스트가 아니라 DB 에 저장된 값을 읽는다. */
    private RecruitCoreApplication find(Long id) {
        entityManager.flush();
        entityManager.clear();
        applicant = userRepository.findById(applicant.getId()).orElseThrow();
        return repository.findById(id).orElseThrow();
    }

    private Snapshot snapshot(Long id) {
        RecruitCoreApplication a = find(id);
        return new Snapshot(a.getSession(), a.getRound(), a.getMotivation(), a.getWish(), a.getStrengths(),
            a.getPledge(), a.getTeam(), a.getFileUrls(), a.getResultStatus(), a.getResultNote(),
            a.getReviewedBy(), a.getReviewedAt(), a.getUpdatedAt());
    }

    private record Snapshot(
        String session, int round, String motivation, String wish, String strengths, String pledge, String team,
        List<String> fileUrls, RecruitCoreResultStatus status, String note, Long reviewedBy, Instant reviewedAt,
        Instant updatedAt) {
    }
}
