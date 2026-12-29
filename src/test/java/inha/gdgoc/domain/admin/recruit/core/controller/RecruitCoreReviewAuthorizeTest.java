package inha.gdgoc.domain.admin.recruit.core.controller;

import static inha.gdgoc.domain.semester.SemesterFixtures.signIn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** 심사 기록의 역할 경계. 지원서 열람과 같이 HR 팀을 포함한 CORE 는 어떤 요청도 할 수 없다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class RecruitCoreReviewAuthorizeTest {

    private static final String URL = "/api/v1/admin/recruit/core/applications/1";
    private static final Long MISSING_ID = -1L;

    @Autowired
    private RecruitCoreReviewController controller;

    @Autowired
    private MockMvc mockMvc;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get(URL + "/review")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(URL + "/interviewer-candidates")).andExpect(status().isUnauthorized());
        mockMvc.perform(put(URL + "/vote").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({"GUEST,", "MEMBER,", "CORE,TECH", "CORE,HR"})
    void LEAD_미만은_아무_요청도_할_수_없다(UserRole role, TeamType team) {
        signIn(1L, role, team);

        for (ThrowingCallable request : requests()) {
            assertThatThrownBy(request).isInstanceOf(AccessDeniedException.class);
        }
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"LEAD", "ORGANIZER", "ADMIN"})
    void LEAD_이상은_역할_검사를_통과한다(UserRole role) {
        signIn(1L, role, null);

        // 없는 지원서라 실패하지만, 역할에서 막힌 것은 아니어야 한다.
        for (ThrowingCallable request : requests()) {
            assertThat(catchThrowable(request)).isNotNull().isNotInstanceOf(AccessDeniedException.class);
        }
    }

    @Test
    void 판단_이유가_없거나_면접관이_넷이면_400_이다() throws Exception {
        signIn(1L, UserRole.LEAD, null);
        MockMvc signedIn = MockMvcBuilders.standaloneSetup(controller)
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .build();

        signedIn.perform(put(URL + "/vote").contentType(MediaType.APPLICATION_JSON)
            .content("{\"vote\":\"APPROVE\",\"comment\":\" \"}")).andExpect(status().isBadRequest());
        signedIn.perform(put(URL + "/interview").contentType(MediaType.APPLICATION_JSON)
            .content("{\"interviewerIds\":[1,2,3,4]}")).andExpect(status().isBadRequest());
    }

    private List<ThrowingCallable> requests() {
        CustomUserDetails me =
            (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return List.of(
            () -> controller.getReview(me, MISSING_ID),
            () -> controller.getCandidates(me, MISSING_ID),
            () -> controller.startInterview(me, MISSING_ID, null),
            () -> controller.updateInterview(me, MISSING_ID, null),
            () -> controller.vote(me, MISSING_ID, null),
            () -> controller.cancelVote(me, MISSING_ID),
            () -> controller.addNote(me, MISSING_ID, null),
            () -> controller.updateNote(me, MISSING_ID, 1L, null),
            () -> controller.deleteNote(me, MISSING_ID, 1L));
    }
}
