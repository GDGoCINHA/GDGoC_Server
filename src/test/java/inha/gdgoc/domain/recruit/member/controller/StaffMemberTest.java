package inha.gdgoc.domain.recruit.member.controller;

import static inha.gdgoc.domain.semester.SemesterFixtures.application;
import static inha.gdgoc.domain.semester.SemesterFixtures.coreApplication;
import static inha.gdgoc.domain.semester.SemesterFixtures.signIn;
import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.member.dto.request.PaymentUpdateRequest;
import inha.gdgoc.domain.recruit.member.dto.response.StaffMemberResponse;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.exception.RecruitMemberErrorCode;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.recruit.member.service.RecruitMemberService;
import inha.gdgoc.domain.semester.SemesterFixtures;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest.Staff;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.entity.SemesterRoster;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.semester.repository.SemesterRosterRepository;
import inha.gdgoc.domain.semester.service.CurrentStaffService;
import inha.gdgoc.domain.semester.service.SemesterTransitionService;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 부원 지원서가 없는 운영진이 명단에 들고, 회비를 관리받고, 자동할당으로 구분되는지 본다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StaffMemberTest {

    private static final AdmissionSemester OLD = AdmissionSemester.Y26_2;
    private static final AdmissionSemester NOW = AdmissionSemester.Y27_1;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RecruitMemberController controller;

    @Autowired
    private RecruitMemberService recruitMemberService;

    @Autowired
    private CurrentStaffService currentStaffService;

    @Autowired
    private SemesterTransitionService transitionService;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterRosterRepository rosterRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecruitMemberRepository recruitMemberRepository;

    @Autowired
    private RecruitCoreApplicationRepository coreApplicationRepository;

    @BeforeEach
    void setUp() {
        semesterRepository.save(Semester.start(OLD, Instant.parse("2026-08-01T00:00:00Z")));
        signIn(null, UserRole.LEAD, TeamType.HR);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 전환할_때_지정한_운영진이_새_학기_명단에_자동할당으로_나온다() {
        User kept = save("0001", UserRole.CORE, TeamType.TECH);
        User picked = save("0002", UserRole.GUEST, null);
        save("0003", UserRole.MEMBER, null);

        transition(
            new Staff(kept.getId(), UserRole.LEAD, TeamType.TECH),
            new Staff(picked.getId(), UserRole.CORE, TeamType.BD));

        assertThat(staff())
            .extracting(StaffMemberResponse::userId, StaffMemberResponse::role, StaffMemberResponse::team,
                StaffMemberResponse::semester, StaffMemberResponse::autoAssigned, StaffMemberResponse::isPayed)
            .containsExactly(
                tuple(kept.getId(), UserRole.LEAD, TeamType.TECH, NOW, true, false),
                tuple(picked.getId(), UserRole.CORE, TeamType.BD, NOW, true, false));
    }

    @Test
    void ORGANIZER_는_포함하고_부원은_빼며_ADMIN_은_직책으로_정한다() {
        save("0001", UserRole.ORGANIZER, null);
        userRepository.save(SemesterFixtures.admin("0002", UserRole.GUEST, null));
        userRepository.save(SemesterFixtures.admin("0005", UserRole.LEAD, TeamType.TECH));
        save("0003", UserRole.MEMBER, null);
        save("0004", UserRole.GUEST, null);

        assertThat(staff())
            .extracting(StaffMemberResponse::name, StaffMemberResponse::role, StaffMemberResponse::admin)
            .containsExactly(
                tuple("사용자0001", UserRole.ORGANIZER, false),
                tuple("사용자0005", UserRole.LEAD, true));
    }

    @Test
    void 이번_학기_부원_지원서가_있는_운영진은_지원자_목록에_있으므로_뺀다() {
        save("0001", UserRole.CORE, TeamType.TECH);
        save("0002", UserRole.CORE, TeamType.TECH);
        recruitMemberRepository.save(application("0001", OLD, true));
        recruitMemberRepository.save(application("0002", AdmissionSemester.Y26_1, true));

        assertThat(staff()).extracting(StaffMemberResponse::name).containsExactly("사용자0002");
    }

    @Test
    void 이번_학기_운영진_지원에_합격한_사람은_자동할당이_아니다() {
        User accepted = save("0001", UserRole.CORE, TeamType.TECH);
        User rejected = save("0002", UserRole.CORE, TeamType.TECH);
        coreApplicationRepository.save(coreApplication(accepted, OLD.label(), RecruitCoreResultStatus.ACCEPTED));
        coreApplicationRepository.save(coreApplication(rejected, OLD.label(), RecruitCoreResultStatus.REJECTED));

        assertThat(staff())
            .extracting(StaffMemberResponse::userId, StaffMemberResponse::autoAssigned)
            .containsExactly(tuple(accepted.getId(), false), tuple(rejected.getId(), true));
        assertThat(currentStaffService.isAutoAssigned(accepted)).isFalse();
        assertThat(currentStaffService.isAutoAssigned(rejected)).isTrue();
    }

    @Test
    void 다음_학기에_미리_합격한_부원은_아직_이번_학기_운영진이_아니다() {
        User early = save("0001", UserRole.CORE, TeamType.TECH);
        RecruitCoreApplication application =
            coreApplication(early, NOW.label(), RecruitCoreResultStatus.ACCEPTED);
        application.recordApplicantBefore(UserRole.MEMBER, null);
        coreApplicationRepository.save(application);

        assertThat(staff()).isEmpty();
        assertThat(currentStaffService.isAutoAssigned(early)).isFalse();

        transition();

        assertThat(staff())
            .extracting(StaffMemberResponse::userId, StaffMemberResponse::autoAssigned)
            .containsExactly(tuple(early.getId(), false));
    }

    @Test
    void 부원은_자동할당이_아니다() {
        assertThat(currentStaffService.isAutoAssigned(save("0001", UserRole.MEMBER, null))).isFalse();
    }

    @Test
    void 회비를_체크해도_역할은_그대로이고_전환하면_명단에_납부로_남고_새_학기는_미납이다() {
        User core = save("0001", UserRole.CORE, TeamType.TECH);

        pay(core, true);
        pay(core, true);
        assertThat(staff()).extracting(StaffMemberResponse::isPayed).containsExactly(true);

        pay(core, false);
        assertThat(staff()).extracting(StaffMemberResponse::isPayed).containsExactly(false);
        assertThat(core.getUserRole()).isEqualTo(UserRole.CORE);

        pay(core, true);
        transition(new Staff(core.getId(), UserRole.CORE, TeamType.TECH));

        assertThat(rosterRepository.findAll()).extracting(SemesterRoster::isPayed).containsExactly(true);
        assertThat(staff()).extracting(StaffMemberResponse::isPayed).containsExactly(false);
    }

    @Test
    void 명단에_없는_사람의_회비는_바꿀_수_없다() {
        User member = save("0001", UserRole.MEMBER, null);

        assertThatThrownBy(() -> pay(member, true))
            .hasFieldOrPropertyWithValue("errorCode", RecruitMemberErrorCode.RECRUIT_MEMBER_NOT_FOUND);
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"CORE", "LEAD", "ORGANIZER"})
    void 운영진은_부원으로_지원할_수_없다(UserRole role) {
        User staff = save("0001", role, null);

        assertThatThrownBy(() -> recruitMemberService.addRecruitMember(Map.of(), null, staff.getId()))
            .hasFieldOrPropertyWithValue("errorCode", RecruitMemberErrorCode.RECRUIT_MEMBER_ALREADY_STAFF);
    }

    @Test
    void 명단은_CORE_부터_보고_회비는_HR팀과_LEAD_이상만_바꾼다() {
        User target = save("0001", UserRole.CORE, TeamType.TECH);

        signIn(null, UserRole.MEMBER, null);
        assertThatThrownBy(this::staff).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> pay(target, true)).isInstanceOf(AccessDeniedException.class);

        signIn(null, UserRole.CORE, TeamType.TECH);
        assertThat(staff()).hasSize(1);
        assertThatThrownBy(() -> pay(target, true)).isInstanceOf(AccessDeniedException.class);

        signIn(null, UserRole.CORE, TeamType.HR);
        pay(target, true);
        assertThat(staff()).extracting(StaffMemberResponse::isPayed).containsExactly(true);
    }

    @Test
    void 비로그인은_볼_수도_바꿀_수도_없다() throws Exception {
        SecurityContextHolder.clearContext();

        mockMvc.perform(get("/api/v1/recruit/member/staff")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/recruit/member/staff/1/payment")
                .contentType(MediaType.APPLICATION_JSON).content("{\"isPayed\":true}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void 화면이_읽는_이름으로_내려준다() {
        save("0001", UserRole.CORE, TeamType.TECH);

        assertThat(objectMapper.valueToTree(staff().get(0)).fieldNames()).toIterable()
            .contains("userId", "isPayed", "autoAssigned", "semester");
    }

    private List<StaffMemberResponse> staff() {
        return controller.getStaff().getBody().data();
    }

    private void pay(User user, boolean isPayed) {
        controller.updateStaffPayment(user.getId(), new PaymentUpdateRequest(isPayed));
    }

    private User save(String key, UserRole role, TeamType team) {
        return userRepository.save(user(key, role, team));
    }

    private void transition(Staff... staff) {
        transitionService.transition(new SemesterTransitionRequest(OLD, NOW, List.of(staff), List.of()), null);
    }
}
