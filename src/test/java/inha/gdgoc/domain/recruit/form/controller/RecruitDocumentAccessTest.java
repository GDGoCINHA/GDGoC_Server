package inha.gdgoc.domain.recruit.form.controller;

import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.form;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.teamForm;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.text;
import static inha.gdgoc.domain.semester.SemesterFixtures.signIn;
import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.admin.recruit.form.controller.RecruitDocumentAdminController;
import inha.gdgoc.domain.admin.recruit.form.dto.request.RecruitDocumentSaveRequest;
import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitGuidePayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitTeamFormPayload;
import inha.gdgoc.domain.recruit.form.service.RecruitDocumentService;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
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
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;

/** 읽기는 누구나, 수정은 LEAD 이상. 안내 문서에는 입금 계좌가 있어 수정 권한이 새면 돈이 엉뚱한 곳으로 간다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecruitDocumentAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecruitDocumentAdminController controller;

    @Autowired
    private RecruitDocumentService service;

    @Autowired
    private UserRepository userRepository;

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/v1/recruit/core/form", "/api/v1/recruit/member/form", "/api/v1/recruit/guide"})
    void 양식과_안내는_로그인_없이_읽는다(String path) throws Exception {
        mockMvc.perform(get(path))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.revision").value(0))
            .andExpect(jsonPath("$.data.content").exists());
        mockMvc.perform(get(path + "/anything")).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/v1/admin/recruit/CORE/form", "/api/v1/admin/recruit/MEMBER/form", "/api/v1/admin/recruit/guide",
        "/api/v1/admin/recruit/core/form/teams/HR"})
    void 비로그인은_수정할_수_없다(String path) throws Exception {
        mockMvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"GUEST", "MEMBER", "CORE"})
    void LEAD_미만은_수정할_수_없다(UserRole role) {
        CustomUserDetails me = signedIn(role);

        assertThatThrownBy(() -> controller.saveForm(me, RecruitType.CORE, formRequest()))
            .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.saveGuide(me, guideRequest()))
            .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.saveCoreTeamForm(me, TeamType.HR, teamFormRequest()))
            .isInstanceOf(AccessDeniedException.class);
        assertThat(service.getForm(RecruitType.CORE).revision()).isZero();
    }

    @Test
    void LEAD_는_본인_팀의_질문만_고친다() throws Exception {
        CustomUserDetails hrLead = signedIn(UserRole.LEAD);

        assertThatThrownBy(() -> controller.saveCoreTeamForm(hrLead, TeamType.TECH, teamFormRequest()))
            .isInstanceOf(AccessDeniedException.class);
        controller.saveCoreTeamForm(hrLead, TeamType.HR, teamFormRequest());

        // 로그인 없이 읽는다.
        SecurityContextHolder.clearContext();
        mockMvc.perform(get("/api/v1/recruit/core/form/teams"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[?(@.team=='HR')].content.questions[0].label").value("팀 질문"))
            .andExpect(jsonPath("$.data[?(@.team=='TECH')].revision").value(0));
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"ORGANIZER", "ADMIN"})
    void ORGANIZER_이상은_모든_팀의_질문을_고친다(UserRole role) {
        CustomUserDetails me = signedIn(role);

        for (TeamType team : TeamType.values()) {
            assertThat(controller.saveCoreTeamForm(me, team, teamFormRequest()).getStatusCode().value()).isEqualTo(200);
        }
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"LEAD", "ORGANIZER", "ADMIN"})
    void LEAD_이상은_수정하고_바로_공개된다(UserRole role) throws Exception {
        CustomUserDetails me = signedIn(role);

        controller.saveForm(me, RecruitType.CORE, formRequest());
        controller.saveGuide(me, guideRequest());

        mockMvc.perform(get("/api/v1/recruit/core/form"))
            .andExpect(jsonPath("$.data.revision").value(1))
            .andExpect(jsonPath("$.data.content.questions[0].label").value("바꾼 질문"));
        mockMvc.perform(get("/api/v1/recruit/member/form"))
            .andExpect(jsonPath("$.data.revision").value(0));
    }

    // 제네릭 요청이라 안쪽 문서까지 해석과 검증이 닿는지 실제 요청으로 본다.
    @Test
    void 규칙에_맞지_않는_문서는_400_이다() throws Exception {
        signedIn(UserRole.LEAD);
        MockMvc signedInMvc = MockMvcBuilders.standaloneSetup(controller)
            .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
            .build();
        String body = """
            {"revision":0,"content":{"introNotes":[],"attachmentNote":null,
             "questions":[{"id":"a","type":"LONG_TEXT","label":"%s","required":true,"maxLength":10}],
             "privacy":[{"category":"모집","purposes":["선발"],"fields":"이름","retention":"종료"}]}}""";

        signedInMvc.perform(put("/api/v1/admin/recruit/CORE/form")
                .contentType(MediaType.APPLICATION_JSON).content(body.formatted("")))
            .andExpect(status().isBadRequest());
        assertThat(service.getForm(RecruitType.CORE).revision()).isZero();

        signedInMvc.perform(put("/api/v1/admin/recruit/CORE/form")
                .contentType(MediaType.APPLICATION_JSON).content(body.formatted("질문")))
            .andExpect(status().isOk());
        assertThat(service.getForm(RecruitType.CORE).revision()).isEqualTo(1);
    }

    private static RecruitDocumentSaveRequest<RecruitFormPayload> formRequest() {
        return new RecruitDocumentSaveRequest<>(0, form(text("a", "바꾼 질문", true, 10)));
    }

    private static RecruitDocumentSaveRequest<RecruitTeamFormPayload> teamFormRequest() {
        return new RecruitDocumentSaveRequest<>(0, teamForm(text("a", "팀 질문", true, 10)));
    }

    private RecruitDocumentSaveRequest<RecruitGuidePayload> guideRequest() {
        return new RecruitDocumentSaveRequest<>(0, service.getGuide().content());
    }

    private CustomUserDetails signedIn(UserRole role) {
        signIn(userRepository.save(user("7777", role, TeamType.HR)).getId(), role, TeamType.HR);
        return (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
