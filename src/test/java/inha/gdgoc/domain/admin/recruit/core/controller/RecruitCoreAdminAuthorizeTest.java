package inha.gdgoc.domain.admin.recruit.core.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 운영진 지원서 열람의 역할 경계.
 *
 * <p>목록과 상세에는 지원자의 연락처·답변·첨부 파일·심사 메모가 실린다. 함께 활동할 사람의 심사 내용이라
 * CORE 는 팀과 관계없이(HR 포함) 볼 수 없고 LEAD 부터 볼 수 있다.
 *
 * <p>spring-security-test 가 없어 프록시된 컨트롤러 빈을 직접 부른다({@code ClubDeleteAuthorizeTest} 와 같다).
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class RecruitCoreAdminAuthorizeTest {

    private static final String LIST_URL = "/api/v1/admin/recruit/core/applications";
    private static final Long MISSING_ID = -1L;

    @Autowired
    private RecruitCoreAdminController controller;

    @Autowired
    private MockMvc mockMvc;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get(LIST_URL).param("session", "2026-2")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(LIST_URL + "/1")).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({"GUEST,", "MEMBER,", "CORE,", "CORE,TECH", "CORE,HR"})
    void LEAD_미만은_목록과_상세를_볼_수_없다(UserRole role, TeamType team) {
        loginAs(role, team);

        assertThatThrownBy(this::list).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.detail(me(), MISSING_ID)).isInstanceOf(AccessDeniedException.class);
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"LEAD", "ORGANIZER", "ADMIN"})
    void LEAD_이상은_목록과_상세의_역할_검사를_통과한다(UserRole role) {
        loginAs(role, null);

        assertThat(catchThrowable(this::list)).isNull();
        // 없는 지원서라 조회는 실패하지만, 역할에서 막힌 것은 아니어야 한다.
        assertThat(catchThrowable(() -> controller.detail(me(), MISSING_ID)))
            .isNotNull()
            .isNotInstanceOf(AccessDeniedException.class);
    }

    private static CustomUserDetails me() {
        return (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    private void list() {
        controller.list("2026-2", null, null, null, 0, 20);
    }

    private static void loginAs(UserRole role, TeamType team) {
        CustomUserDetails user = new CustomUserDetails(
            1L,
            "user",
            "session",
            List.of(new SimpleGrantedAuthority("ROLE_" + role.name())),
            role,
            team);
        SecurityContextHolder.getContext()
            .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
}
