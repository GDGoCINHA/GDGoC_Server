package inha.gdgoc.domain.semester.controller;

import static inha.gdgoc.domain.semester.SemesterFixtures.signIn;
import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest;
import inha.gdgoc.domain.semester.dto.response.SemesterRosterResponse;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.exception.SemesterErrorCode;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 학기 API 의 권한 경계. 전환은 부원 전체의 역할을 바꾸므로 여기가 뚫리면 되돌리기 어렵다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SemesterAccessTest {

    private static final AdmissionSemester OLD = AdmissionSemester.Y26_2;
    private static final AdmissionSemester NEW = AdmissionSemester.Y27_1;
    private static final SemesterTransitionRequest REQUEST = new SemesterTransitionRequest(OLD, NEW, List.of(), List.of());

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SemesterAdminController controller;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private UserRepository userRepository;

    private Long coreId;

    @BeforeEach
    void setUp() {
        semesterRepository.save(Semester.start(OLD, Instant.parse("2026-08-01T00:00:00Z")));
        userRepository.save(user("0001", UserRole.MEMBER, null));
        coreId = userRepository.save(user("0002", UserRole.CORE, TeamType.TECH)).getId();
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 현재_학기는_로그인_없이_본다() throws Exception {
        mockMvc.perform(get("/api/v1/semesters/current"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.code").value("Y26_2"))
            .andExpect(jsonPath("$.data.label").value("2026-2"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/v1/admin/semesters",
        "/api/v1/admin/semesters/Y26_2/roster",
        "/api/v1/admin/semesters/transition/preview",
        "/api/v1/semesters/current/anything"})
    void 나머지는_로그인이_필요하다(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
    }

    @Test
    void 비로그인은_전환할_수_없다() throws Exception {
        mockMvc.perform(post("/api/v1/admin/semesters/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"from\":\"Y26_2\",\"to\":\"Y27_1\",\"staff\":[],\"previousRoles\":[]}"))
            .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"GUEST", "MEMBER", "CORE", "LEAD"})
    void ORGANIZER_미만은_전환과_미리보기를_할_수_없다(UserRole role) {
        CustomUserDetails me = signedIn(role, TeamType.HR);

        assertDenied(() -> controller.preview());
        assertDenied(() -> controller.transition(me, REQUEST));
        assertThat(semesterRepository.findById(NEW)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"ORGANIZER", "ADMIN"})
    void ORGANIZER_이상은_전환할_수_있다(UserRole role) {
        CustomUserDetails me = signedIn(role, null);

        assertThat(controller.preview().getBody().data().rosterCount()).isEqualTo(2);
        assertThat(controller.transition(me, REQUEST).getBody().data().rosterCount()).isEqualTo(2);
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"GUEST", "MEMBER"})
    void 부원은_학기_목록과_명단을_볼_수_없다(UserRole role) {
        CustomUserDetails me = signedIn(role, null);

        assertDenied(() -> controller.list());
        assertDenied(() -> controller.roster(me, OLD, null, null, null, 0, 20));
    }

    @Test
    void CORE_는_명단을_보지만_연락처는_받지_않는다() {
        controller.transition(signedIn(UserRole.ORGANIZER, null), REQUEST);

        assertThat(roster(signedIn(UserRole.CORE, TeamType.TECH), null))
            .extracting(SemesterRosterResponse::name).containsExactly("사용자0002", "사용자0001");
        assertThat(roster(signedIn(UserRole.CORE, TeamType.TECH), null))
            .allSatisfy(row -> {
                assertThat(row.phoneNumber()).isNull();
                assertThat(row.email()).isNull();
            });
        assertThat(roster(signedIn(UserRole.CORE, TeamType.HR), null))
            .allSatisfy(row -> assertThat(row.phoneNumber()).isNotBlank());
        assertThat(roster(signedIn(UserRole.LEAD, TeamType.BD), null))
            .allSatisfy(row -> assertThat(row.email()).isNotBlank());
        assertThat(roster(signedIn(UserRole.LEAD, TeamType.BD), "0001"))
            .extracting(SemesterRosterResponse::role).containsExactly(UserRole.MEMBER);
        assertThat(controller.list().getBody().data())
            .extracting(semester -> semester.code() + ":" + semester.rosterCount())
            .containsExactly("Y27_1:0", "Y26_2:2");
    }

    @Test
    void 등록되지_않은_학기의_명단은_없다() {
        CustomUserDetails me = signedIn(UserRole.LEAD, TeamType.HR);

        assertThatThrownBy(() -> controller.roster(me, AdmissionSemester.Y21_2, null, null, null, 0, 20))
            .hasFieldOrPropertyWithValue("errorCode", SemesterErrorCode.SEMESTER_NOT_FOUND);
    }

    private List<SemesterRosterResponse> roster(CustomUserDetails me, String q) {
        return controller.roster(me, OLD, q, null, null, 0, 20).getBody().data();
    }

    private CustomUserDetails signedIn(UserRole role, TeamType team) {
        signIn(coreId, role, team);
        return (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    private static void assertDenied(Runnable call) {
        assertThatThrownBy(call::run).isInstanceOf(AccessDeniedException.class);
    }
}
