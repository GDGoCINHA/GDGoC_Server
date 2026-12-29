package inha.gdgoc.domain.semester.service;

import static inha.gdgoc.domain.semester.SemesterFixtures.application;
import static inha.gdgoc.domain.semester.SemesterFixtures.approvals;
import static inha.gdgoc.domain.semester.SemesterFixtures.coreApplication;
import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.BDDMockito.given;

import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreApplicationAcceptRequest;
import inha.gdgoc.domain.admin.recruit.core.service.RecruitCoreAdminService;
import inha.gdgoc.domain.auth.dto.GoogleUserInfo;
import inha.gdgoc.domain.auth.dto.request.SignupRequest;
import inha.gdgoc.domain.auth.service.AuthService;
import inha.gdgoc.domain.auth.service.GoogleTokenVerifier;
import inha.gdgoc.domain.club.club.entity.ClubTerm;
import inha.gdgoc.domain.club.club.repository.ClubTermRepository;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreInterviewerRepository;
import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.recruit.member.service.RecruitMemberService;
import inha.gdgoc.domain.semester.SemesterFixtures;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest.PreviousRole;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest.Staff;
import inha.gdgoc.domain.semester.dto.response.SemesterTransitionPreviewResponse;
import inha.gdgoc.domain.semester.dto.response.SemesterTransitionPreviewResponse.AcceptedStaff;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.entity.SemesterRoster;
import inha.gdgoc.domain.semester.enums.SemesterStatus;
import inha.gdgoc.domain.semester.exception.SemesterErrorCode;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.semester.repository.SemesterRosterRepository;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.audit.AuditDetails;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.BDDMockito;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

/**
 * 학기 전환이 명단을 남기고 역할을 바꾸는 규칙을 실제 저장까지 거쳐 검증한다.
 *
 * <p>여기가 깨지면 지난 학기 부원이 새 학기 권한을 그대로 갖거나, 지난 학기 기록이 사라진다.
 */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class SemesterTransitionServiceTest {

    private static final AdmissionSemester OLD = AdmissionSemester.Y26_2;
    private static final AdmissionSemester NEW = AdmissionSemester.Y27_1;

    @Autowired
    private SemesterTransitionService transitionService;

    @Autowired
    private CurrentSemesterService currentSemesterService;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterRosterRepository rosterRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecruitMemberRepository recruitMemberRepository;

    @Autowired
    private RecruitMemberService recruitMemberService;

    @Autowired
    private RecruitCoreApplicationRepository coreApplicationRepository;

    @Autowired
    private RecruitCoreAdminService coreAdminService;

    @Autowired
    private RecruitCoreInterviewerRepository interviewerRepository;

    @Autowired
    private ClubTermRepository clubTermRepository;

    @Autowired
    private AuthService authService;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private StringRedisTemplate redisTemplate;

    @MockitoBean
    private GoogleTokenVerifier googleTokenVerifier;

    private Long actorId;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        recruitMemberRepository.deleteAll();
        // 명단에 섞이지 않도록 GUEST 로 둔다. 실행 권한은 SemesterAccessTest 가 본다.
        actorId = save("0000", UserRole.GUEST, null).getId();
        semesterRepository.save(Semester.start(OLD, Instant.parse("2026-08-01T00:00:00Z")));
        BDDMockito.given(redisTemplate.opsForValue()).willReturn(Mockito.mock(ValueOperations.class));
    }

    @Test
    void 부원과_운영진은_GUEST_가_되고_ORGANIZER_이상은_유지된다() {
        User member = save("0001", UserRole.MEMBER, null);
        User core = save("0002", UserRole.CORE, TeamType.TECH);
        User lead = save("0003", UserRole.LEAD, TeamType.HR);
        User organizer = save("0004", UserRole.ORGANIZER, TeamType.HQ);
        User adminLead = userRepository.save(SemesterFixtures.admin("0005", UserRole.LEAD, TeamType.BD));
        User guest = save("0006", UserRole.GUEST, null);

        transition();

        assertThat(AuditDetails.current()).contains("학기: ", " → ", "전환 뒤 인원: ");

        assertThat(List.of(member, core, lead, guest)).allSatisfy(user -> assertRole(user, UserRole.GUEST, null));
        assertRole(organizer, UserRole.ORGANIZER, TeamType.HQ);
        // 직책은 다른 사람과 똑같이 바뀌고 ADMIN 권한만 남는다.
        assertRole(adminLead, UserRole.GUEST, null);
        assertThat(userRepository.findById(adminLead.getId()).orElseThrow().getAuthority()).isEqualTo(UserRole.ADMIN);
    }

    @Test
    void 명단에_전환_전_역할과_팀과_납부_여부가_남는다() {
        save("0001", UserRole.MEMBER, null);
        save("0002", UserRole.CORE, TeamType.TECH);
        save("0003", UserRole.GUEST, null);
        RecruitMember paid = recruitMemberRepository.save(application("0001", OLD, true));

        transition();

        assertThat(roster())
            .extracting(SemesterRoster::getStudentId, SemesterRoster::getRole, SemesterRoster::getTeam,
                SemesterRoster::isPayed, SemesterRoster::getRecruitMemberId, SemesterRoster::getRoleAfter)
            .containsExactlyInAnyOrder(
                tuple("12200001", UserRole.MEMBER, null, true, paid.getId(), UserRole.GUEST),
                tuple("12200002", UserRole.CORE, TeamType.TECH, false, null, UserRole.GUEST));
    }

    @Test
    void 회비를_냈지만_가입하지_않은_지원자도_명단에_남는다() {
        recruitMemberRepository.save(application("0001", OLD, true));
        recruitMemberRepository.save(application("0002", OLD, false));
        recruitMemberRepository.save(application("0003", AdmissionSemester.Y26_1, true));

        transition();

        assertThat(roster()).singleElement().satisfies(row -> {
            assertThat(row.getStudentId()).isEqualTo("12200001");
            assertThat(row.getUserId()).isNull();
            assertThat(row.getRole()).isEqualTo(UserRole.MEMBER);
            assertThat(row.getRoleAfter()).isNull();
        });
    }

    @Test
    void 명단은_프로필을_고치거나_계정을_지워도_변하지_않는다() {
        User edited = save("0001", UserRole.MEMBER, null);
        User deleted = save("0002", UserRole.MEMBER, null);
        transition();

        reload(edited).updateProfile("개명", "EEE", "01099999999");
        userRepository.delete(reload(deleted));

        assertThat(roster()).extracting(SemesterRoster::getName, SemesterRoster::getPhoneNumber)
            .containsExactlyInAnyOrder(tuple("사용자0001", "01000000001"), tuple("사용자0002", "01000000002"));
    }

    @Test
    void 새_학기_합격자는_CORE_가_되고_명단에는_합격_전_역할이_남는다() {
        User member = save("0001", UserRole.MEMBER, null);
        User oldCore = save("0002", UserRole.CORE, TeamType.HR);
        accept(member);
        accept(oldCore);

        transition();

        assertRole(member, UserRole.CORE, TeamType.TECH);
        assertRole(oldCore, UserRole.CORE, TeamType.TECH);
        assertThat(roster())
            .extracting(SemesterRoster::getStudentId, SemesterRoster::getRole, SemesterRoster::getTeam,
                SemesterRoster::getRoleAfter)
            .containsExactlyInAnyOrder(
                tuple("12200001", UserRole.MEMBER, null, UserRole.CORE),
                tuple("12200002", UserRole.CORE, TeamType.HR, UserRole.CORE));
    }

    @Test
    void 지난_학기에_없던_합격자는_지난_학기_명단에_들어가지_않는다() {
        User newcomer = save("0001", UserRole.GUEST, null);
        accept(newcomer);

        transition();

        assertRole(newcomer, UserRole.CORE, TeamType.TECH);
        assertThat(roster()).isEmpty();
    }

    @Test
    void 합격한_뒤_역할을_내린_사람은_합격자로_치지_않는다() {
        User revoked = save("0001", UserRole.MEMBER, null);
        accept(revoked);
        reload(revoked).changeRole(UserRole.MEMBER);
        reload(revoked).changeTeam(null);

        transition();

        assertRole(revoked, UserRole.GUEST, null);
        assertThat(roster()).extracting(SemesterRoster::getRole).containsExactly(UserRole.MEMBER);
    }

    @Test
    void 지정한_사람은_LEAD_가_된다() {
        User core = save("0001", UserRole.CORE, TeamType.TECH);

        transition(new Staff(core.getId(), UserRole.LEAD, TeamType.BD));

        assertRole(core, UserRole.LEAD, TeamType.BD);
        assertThat(roster()).extracting(SemesterRoster::getRole, SemesterRoster::getRoleAfter)
            .containsExactly(tuple(UserRole.CORE, UserRole.LEAD));
    }

    @Test
    void 지원하지_않은_사람도_CORE_로_지정할_수_있고_합격자의_팀도_바꿀_수_있다() {
        User member = save("0001", UserRole.MEMBER, null);
        User acceptedUser = save("0002", UserRole.GUEST, null);
        accept(acceptedUser);

        transition(
            new Staff(member.getId(), UserRole.CORE, TeamType.HR),
            new Staff(acceptedUser.getId(), UserRole.CORE, TeamType.BD));

        assertRole(member, UserRole.CORE, TeamType.HR);
        assertRole(acceptedUser, UserRole.CORE, TeamType.BD);
    }

    @Test
    void 이전_역할이_없는_합격자는_지정한_역할로_명단에_남는다() {
        User newcomer = saveAcceptedWithoutHistory("0001");
        User oldMember = saveAcceptedWithoutHistory("0002");

        transitionService.transition(
            new SemesterTransitionRequest(OLD, NEW, List.of(), List.of(
                new PreviousRole(newcomer.getId(), UserRole.GUEST),
                new PreviousRole(oldMember.getId(), UserRole.MEMBER))),
            actorId);

        assertRole(newcomer, UserRole.CORE, TeamType.TECH);
        assertThat(roster())
            .extracting(SemesterRoster::getStudentId, SemesterRoster::getRole, SemesterRoster::getTeam)
            .containsExactly(tuple("12200002", UserRole.MEMBER, null));
    }

    @Test
    void 이미_기록된_이전_역할은_바꿀_수_없다() {
        User member = save("0001", UserRole.MEMBER, null);
        accept(member);

        assertError(
            () -> transitionService.transition(
                new SemesterTransitionRequest(
                    OLD, NEW, List.of(), List.of(new PreviousRole(member.getId(), UserRole.GUEST))),
                actorId),
            SemesterErrorCode.INVALID_PREVIOUS_ROLE);
    }

    @Test
    void 운영진으로_지정할_수_없는_사람이_있으면_거절한다() {
        User core = save("0001", UserRole.CORE, TeamType.TECH);
        User organizer = save("0002", UserRole.ORGANIZER, null);
        Staff valid = new Staff(core.getId(), UserRole.LEAD, TeamType.TECH);

        assertError(() -> transition(new Staff(-1L, UserRole.LEAD, TeamType.TECH)), SemesterErrorCode.INVALID_STAFF);
        assertError(() -> transition(new Staff(organizer.getId(), UserRole.LEAD, TeamType.TECH)), SemesterErrorCode.INVALID_STAFF);
        assertError(
            () -> transition(new Staff(core.getId(), UserRole.ORGANIZER, TeamType.TECH)), SemesterErrorCode.INVALID_STAFF);
        assertError(() -> transition(valid, valid), SemesterErrorCode.INVALID_STAFF);

        User withdrawn = save("0003", UserRole.MEMBER, null);
        withdrawn.withdraw(Instant.now());
        assertError(
            () -> transition(new Staff(withdrawn.getId(), UserRole.LEAD, TeamType.TECH)), SemesterErrorCode.INVALID_STAFF);
        assertRole(core, UserRole.CORE, TeamType.TECH);
        assertThat(currentSemesterService.current()).isEqualTo(OLD);
    }

    @Test
    void 두_번_실행하면_거절한다() {
        transition();

        assertError(this::transition, SemesterErrorCode.SEMESTER_ALREADY_CHANGED);
        assertThat(semesterRepository.findAll())
            .extracting(Semester::getCode, Semester::getStatus)
            .containsExactlyInAnyOrder(
                tuple(OLD, SemesterStatus.CLOSED), tuple(NEW, SemesterStatus.ACTIVE));
        assertThat(semesterRepository.findById(OLD).orElseThrow().getClosedBy()).isEqualTo(actorId);
    }

    @Test
    void 바로_다음_학기가_아니면_거절한다() {
        assertError(
            () -> transitionService.transition(
                new SemesterTransitionRequest(OLD, AdmissionSemester.Y27_2, List.of(), List.of()), actorId),
            SemesterErrorCode.INVALID_NEXT_SEMESTER);
    }

    @Test
    void 다음_학기에도_같은_절차로_다시_전환할_수_있다() {
        User returning = save("0001", UserRole.MEMBER, null);
        User staff = save("0002", UserRole.GUEST, null);
        accept(staff);
        transition();
        reload(returning).changeRole(UserRole.MEMBER);

        transitionService.transition(
            new SemesterTransitionRequest(NEW, AdmissionSemester.Y27_2, List.of(), List.of()), actorId);

        assertRole(returning, UserRole.GUEST, null);
        assertRole(staff, UserRole.GUEST, null);
        assertThat(currentSemesterService.current()).isEqualTo(AdmissionSemester.Y27_2);
        assertThat(clubTermRepository.findTopByClosedAtIsNullOrderByIdDesc().orElseThrow().getName())
            .isEqualTo("2027-2학기");
        assertThat(rosterRepository.findAll())
            .extracting(SemesterRoster::getSemester, SemesterRoster::getUserId, SemesterRoster::getRole)
            .containsExactlyInAnyOrder(
                tuple(OLD, returning.getId(), UserRole.MEMBER),
                tuple(NEW, returning.getId(), UserRole.MEMBER),
                tuple(NEW, staff.getId(), UserRole.CORE));
    }

    // 전환 전에는 26-2 납부자가 로그인할 때마다 MEMBER 로 되돌아갔다. 강등이 풀리면 안 된다.
    @Test
    void 전환_뒤에는_지난_학기_납부로_승격되지_않고_새_학기_납부로만_승격된다() {
        recruitMemberRepository.save(application("0001", OLD, true));
        recruitMemberRepository.save(application("0002", NEW, true));
        transition();

        authService.signup(signup("0001"));
        authService.signup(signup("0002"));

        assertThat(roleOf("0001")).isEqualTo(UserRole.GUEST);
        assertThat(roleOf("0002")).isEqualTo(UserRole.MEMBER);
    }

    @Test
    void 전환_뒤에는_지난_학기_입금과_합격_처리를_바꿀_수_없다() {
        RecruitMember unpaid = recruitMemberRepository.save(application("0001", OLD, false));
        User applicant = save("0002", UserRole.GUEST, null);
        RecruitCoreApplication oldCore = coreApplicationRepository.save(
            coreApplication(applicant, OLD.label(), RecruitCoreResultStatus.SUBMITTED));
        RecruitCoreApplication newCore = coreApplicationRepository.save(
            coreApplication(applicant, NEW.label(), RecruitCoreResultStatus.SUBMITTED));
        transition();

        assertError(() -> recruitMemberService.updatePayment(unpaid.getId(), true), SemesterErrorCode.SEMESTER_CLOSED);
        assertError(() -> acceptApplication(oldCore.getId()), SemesterErrorCode.SEMESTER_CLOSED);

        acceptApplication(newCore.getId());
        assertRole(applicant, UserRole.CORE, TeamType.TECH);
    }

    @Test
    void 열린_기수를_닫고_새_기수를_연다() {
        ClubTerm old = clubTermRepository.save(ClubTerm.create("2026-2학기", new BigDecimal("0.60")));

        transition();

        assertThat(old.isClosed()).isTrue();
        ClubTerm opened = clubTermRepository.findTopByClosedAtIsNullOrderByIdDesc().orElseThrow();
        assertThat(opened.getName()).isEqualTo("2027-1학기");
        assertThat(opened.getAttendanceRatio()).isEqualByComparingTo("0.60");
    }

    @Test
    void 새_기수를_미리_만들어_두었으면_그대로_쓴다() {
        ClubTerm prepared = clubTermRepository.save(ClubTerm.create("2027-1학기", new BigDecimal("0.70")));

        transition();

        assertThat(clubTermRepository.findAllByClosedAtIsNullOrderById()).containsExactly(prepared);
    }

    @Test
    void 미리보기는_전환_결과와_같고_아무것도_바꾸지_않는다() {
        User member = save("0001", UserRole.MEMBER, null);
        User core = save("0002", UserRole.CORE, TeamType.HR);
        save("0003", UserRole.ORGANIZER, null);
        accept(core);
        recruitMemberRepository.save(application("0004", OLD, true));
        User waiting = save("0005", UserRole.GUEST, null);
        coreApplicationRepository.save(coreApplication(waiting, NEW.label(), RecruitCoreResultStatus.IN_REVIEW));
        User unknown = save("0006", UserRole.CORE, TeamType.BD);
        coreApplicationRepository.save(coreApplication(unknown, NEW.label(), RecruitCoreResultStatus.ACCEPTED));
        clubTermRepository.save(ClubTerm.create("2026-2학기", new BigDecimal("0.50")));

        SemesterTransitionPreviewResponse preview = transitionService.preview();

        assertThat(preview.from().label()).isEqualTo("2026-2");
        assertThat(preview.to().label()).isEqualTo("2027-1");
        assertThat(preview.paidWithoutAccountCount()).isEqualTo(1);
        assertThat(preview.demoted()).isEqualTo(Map.of(UserRole.MEMBER, 1L));
        assertThat(preview.kept()).isEqualTo(Map.of(UserRole.ORGANIZER, 1L));
        assertThat(preview.accepted())
            .extracting(AcceptedStaff::userId, AcceptedStaff::roleBefore, AcceptedStaff::roleAfter)
            .containsExactly(
                tuple(core.getId(), UserRole.CORE, UserRole.CORE),
                tuple(unknown.getId(), null, UserRole.CORE));
        assertThat(preview.undecidedCoreApplicationCount()).isEqualTo(1);
        assertThat(preview.closingClubTerms()).containsExactly("2026-2학기");
        assertRole(member, UserRole.MEMBER, null);
        assertThat(roster()).isEmpty();

        transition();
        assertThat(roster()).hasSize((int) preview.rosterCount());
    }

    private User save(String key, UserRole role, TeamType team) {
        return userRepository.save(user(key, role, team));
    }

    private User saveAcceptedWithoutHistory(String key) {
        User user = save(key, UserRole.CORE, TeamType.TECH);
        coreApplicationRepository.save(coreApplication(user, NEW.label(), RecruitCoreResultStatus.ACCEPTED));
        return user;
    }

    private void accept(User user) {
        acceptApplication(coreApplicationRepository.save(
            coreApplication(user, NEW.label(), RecruitCoreResultStatus.SUBMITTED)).getId());
    }

    private void acceptApplication(Long applicationId) {
        coreApplicationRepository.findById(applicationId).orElseThrow().passDocument(actorId, "서류 통과", Instant.now());
        interviewerRepository.saveAll(approvals(applicationId));
        coreAdminService.accept(
            applicationId, actorId, new RecruitCoreApplicationAcceptRequest("합격", true));
    }

    private void transition(Staff... staff) {
        transitionService.transition(new SemesterTransitionRequest(OLD, NEW, List.of(staff), List.of()), actorId);
    }

    private void transition() {
        transition(new Staff[0]);
    }

    private List<SemesterRoster> roster() {
        entityManager.flush();
        entityManager.clear();
        return rosterRepository.findAll().stream().filter(row -> row.getSemester() == OLD).toList();
    }

    /** 영속성 컨텍스트가 아니라 DB 에 저장된 값을 읽는다. */
    private User reload(User user) {
        entityManager.flush();
        entityManager.clear();
        return userRepository.findById(user.getId()).orElseThrow();
    }

    private void assertRole(User user, UserRole role, TeamType team) {
        User saved = reload(user);
        assertThat(saved.getUserRole()).isEqualTo(role);
        assertThat(saved.getTeam()).isEqualTo(team);
    }

    private UserRole roleOf(String key) {
        return userRepository.findByOauthSubject("semester-" + key).orElseThrow().getUserRole();
    }

    private static void assertError(Runnable call, SemesterErrorCode code) {
        assertThatThrownBy(call::run).hasFieldOrPropertyWithValue("errorCode", code);
    }

    private SignupRequest signup(String key) {
        given(googleTokenVerifier.verify("token-" + key)).willReturn(
            GoogleUserInfo.builder().sub("semester-" + key).email("user" + key + "@inha.edu").build());

        SignupRequest request = new SignupRequest();
        request.setIdToken("token-" + key);
        request.setName("사용자" + key);
        request.setStudentId("1220" + key);
        request.setMajor("컴퓨터공학과");
        request.setPhoneNumber("0100000" + key);
        return request;
    }
}
