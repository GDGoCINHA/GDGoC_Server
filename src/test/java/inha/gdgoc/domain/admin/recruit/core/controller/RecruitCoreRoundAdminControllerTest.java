package inha.gdgoc.domain.admin.recruit.core.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreRoundUpdateRequest;
import inha.gdgoc.domain.recruit.core.dto.RecruitCoreRoundInfo;
import inha.gdgoc.domain.recruit.core.service.RecruitCoreRoundService;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 모집 회차 변경은 지원 창구를 여는 일이라 LEAD 이상만 할 수 있다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecruitCoreRoundAdminControllerTest {

    private static final String URL = "/api/v1/admin/recruit/core/round";
    private static final RecruitCoreRoundUpdateRequest SECOND_ROUND = new RecruitCoreRoundUpdateRequest("2027-1", 2);

    @Autowired
    private RecruitCoreRoundAdminController controller;

    @Autowired
    private RecruitCoreRoundService roundService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private Validator validator;

    @Autowired
    private MockMvc mockMvc;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content("{\"session\":\"2027-1\",\"round\":2}"))
            .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({"MEMBER,", "CORE,", "CORE,HR"})
    void LEAD_미만은_볼_수도_바꿀_수도_없다(UserRole role, TeamType team) {
        CustomUserDetails me = loginAs(1L, role, team);

        assertThatThrownBy(() -> controller.getRound()).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.updateRound(me, SECOND_ROUND)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void LEAD_가_바꾸면_공개_모집_기간_응답에도_반영된다() throws Exception {
        User lead = userRepository.save(User.builder()
            .name("김리드")
            .oauthSubject("recruit-core-round-lead")
            .major("컴퓨터공학과")
            .studentId("12200002")
            .phoneNumber("01000000002")
            .email("lead@inha.edu")
            .userRole(UserRole.LEAD)
            .build());
        CustomUserDetails me = loginAs(lead.getId(), UserRole.LEAD, null);

        controller.updateRound(me, SECOND_ROUND);

        assertThat(roundService.getCurrent()).isEqualTo(new RecruitCoreRoundInfo("2027-1", 2));
        SecurityContextHolder.clearContext();
        mockMvc.perform(get("/api/v1/recruit/core/period"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.session").value("2027-1"))
            .andExpect(jsonPath("$.round").value(2));
    }

    @ParameterizedTest
    @CsvSource({"2027-1,1,true", "2026-2,9,true", "27-1,1,false", "2027-3,1,false", "2027-1,0,false",
        "2027-1,10,false", ",1,false", "2027-1,,false"})
    void 회차와_차수의_형식을_검사한다(String session, Integer round, boolean valid) {
        assertThat(validator.validate(new RecruitCoreRoundUpdateRequest(session, round)).isEmpty()).isEqualTo(valid);
    }

    private static CustomUserDetails loginAs(Long id, UserRole role, TeamType team) {
        CustomUserDetails user = new CustomUserDetails(
            id, "user", "session", List.of(new SimpleGrantedAuthority("ROLE_" + role.name())), role, team);
        SecurityContextHolder.getContext()
            .setAuthentication(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        return user;
    }
}
