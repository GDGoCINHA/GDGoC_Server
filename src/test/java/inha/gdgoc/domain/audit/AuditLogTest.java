package inha.gdgoc.domain.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.audit.entity.AuditLog;
import inha.gdgoc.domain.audit.repository.AuditLogRepository;
import inha.gdgoc.domain.auth.service.AdminLoginLimiter;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.support.AccessTokens;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

/** 감사로그는 따로 커밋하므로 이 테스트는 트랜잭션으로 감싸지 않는다. 계정 번호로 자기 기록만 골라 본다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Import(AccessTokens.class)
class AuditLogTest {

  private static final String LOGS = "/api/v1/admin/audit-logs";

  @Autowired private MockMvc mockMvc;
  @Autowired private AccessTokens accounts;
  @Autowired private UserRepository userRepository;
  @MockitoSpyBean private AuditLogRepository auditLogRepository;

  /** 시도 횟수를 Redis 에 센다. 테스트 환경에는 Redis 가 없어 대체한다. */
  @MockitoBean private AdminLoginLimiter adminLoginLimiter;

  @Test
  void 역할을_바꾸면_누가_누구를_어떻게_바꿨는지_남는다() throws Exception {
    User organizer = accounts.save(UserRole.ORGANIZER);
    User target = accounts.save(UserRole.MEMBER);

    changeRole(organizer, target, "CORE").andExpect(status().isOk());

    AuditLog log = onlyLogOf(organizer);
    assertThat(log.getAction()).isEqualTo("유저 역할·팀 변경");
    assertThat(log.getActorName()).isEqualTo(organizer.getName());
    assertThat(log.getActorRole()).isEqualTo(UserRole.ORGANIZER);
    assertThat(log.getTarget()).isEqualTo("userId=" + target.getId());
    assertThat(log.getDetail()).isEqualTo("역할: MEMBER → CORE, 팀: 없음 → TECH");
    assertThat(log.getStatus()).isEqualTo(200);
  }

  @Test
  void 권한이_부족해_거절된_시도도_남는다() throws Exception {
    User core = accounts.save(UserRole.CORE);
    User target = accounts.save(UserRole.MEMBER);

    mockMvc
        .perform(
            delete("/api/v1/admin/users/{id}", target.getId())
                .header(HttpHeaders.AUTHORIZATION, accounts.bearer(core)))
        .andExpect(status().isForbidden());

    AuditLog log = onlyLogOf(core);
    assertThat(log.getAction()).isEqualTo("유저 탈퇴 처리");
    assertThat(log.getStatus()).isEqualTo(403);
  }

  @Test
  void ADMIN_이_한_일은_직책과_함께_남는다() throws Exception {
    User admin = accounts.saveAdmin(UserRole.LEAD);

    changeRole(admin, accounts.save(UserRole.MEMBER), "CORE").andExpect(status().isOk());

    AuditLog log = onlyLogOf(admin);
    assertThat(log.getActorRole()).isEqualTo(UserRole.LEAD);
    assertThat(log.isActorAdmin()).isTrue();
  }

  @Test
  void 유저_목록을_본_것은_남지만_검색어는_남지_않는다() throws Exception {
    User core = accounts.save(UserRole.CORE);

    mockMvc
        .perform(
            get("/api/v1/admin/users")
                .param("q", "비밀검색어")
                .header(HttpHeaders.AUTHORIZATION, accounts.bearer(core)))
        .andExpect(status().isOk());

    AuditLog log = onlyLogOf(core);
    assertThat(log.getAction()).isEqualTo("유저 목록 열람");
    assertThat(log.getEndpoint() + log.getTarget() + log.getDetail()).doesNotContain("비밀검색어");
  }

  @Test
  void 부원이_한_일과_단순_조회는_남지_않는다() throws Exception {
    User member = accounts.save(UserRole.MEMBER);
    User core = accounts.save(UserRole.CORE);

    mockMvc
        .perform(
            delete("/api/v1/board/free/{id}", 987654321)
                .header(HttpHeaders.AUTHORIZATION, accounts.bearer(member)))
        .andExpect(status().is4xxClientError());
    mockMvc
        .perform(
            get("/api/v1/admin/semesters").header(HttpHeaders.AUTHORIZATION, accounts.bearer(core)))
        .andExpect(status().isOk());

    assertThat(logsOf(member)).isEmpty();
    assertThat(logsOf(core)).isEmpty();
  }

  @Test
  void 관리자_로그인에_실패해도_남고_입력한_아이디와_비밀번호는_남지_않는다() throws Exception {
    long before = countAll();

    mockMvc
        .perform(
            post("/api/v1/auth/admin/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"adminId\":\"typed-id\",\"password\":\"typed-pw\"}"))
        .andExpect(status().isUnauthorized());

    AuditLog log = auditLogRepository.findAll((r, q, b) -> null, latest()).getContent().get(0);
    assertThat(countAll()).isEqualTo(before + 1);
    assertThat(log.getAction()).isEqualTo("관리자 로그인");
    assertThat(log.getStatus()).isEqualTo(401);
    assertThat(log.getActorName() + log.getDetail()).doesNotContain("typed");
  }

  @Test
  void 감사로그를_저장하지_못해도_작업은_성공한다() throws Exception {
    User organizer = accounts.save(UserRole.ORGANIZER);
    User target = accounts.save(UserRole.MEMBER);
    willThrow(new IllegalStateException("down")).given(auditLogRepository).save(any());

    changeRole(organizer, target, "CORE").andExpect(status().isOk());

    assertThat(userRepository.findById(target.getId()).orElseThrow().getUserRole())
        .isEqualTo(UserRole.CORE);
  }

  @ParameterizedTest
  @EnumSource(value = UserRole.class)
  void 감사로그는_LEAD_이상만_본다(UserRole role) throws Exception {
    User viewer = accounts.save(role);
    if (role == UserRole.CORE) {
      viewer.changeTeam(TeamType.HR);
      userRepository.save(viewer);
    }

    mockMvc
        .perform(get(LOGS).header(HttpHeaders.AUTHORIZATION, accounts.bearer(viewer)))
        .andExpect(
            UserRole.hasAtLeast(role, UserRole.LEAD) ? status().isOk() : status().isForbidden());
  }

  @Test
  void 로그인하지_않으면_감사로그를_볼_수_없다() throws Exception {
    mockMvc.perform(get(LOGS)).andExpect(status().isUnauthorized());
  }

  @Test
  void 행위와_기간으로_거르고_특수문자는_글자_그대로_찾는다() throws Exception {
    User organizer = accounts.save(UserRole.ORGANIZER);
    changeRole(organizer, accounts.save(UserRole.MEMBER), "CORE");
    String token = accounts.bearer(organizer);

    mockMvc
        .perform(get(LOGS).param("action", "역할·팀").header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(jsonPath("$.data[0].actorUserId").value(organizer.getId()));
    mockMvc
        .perform(get(LOGS).param("action", "%").header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(jsonPath("$.meta.totalElements").value(0));
    mockMvc
        .perform(get(LOGS).param("to", "2020-01-01").header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(jsonPath("$.meta.totalElements").value(0));
  }

  @Test
  void 감사로그를_지우거나_고치는_API_는_없다() throws Exception {
    String admin = accounts.bearer(UserRole.ADMIN);

    mockMvc
        .perform(delete(LOGS).header(HttpHeaders.AUTHORIZATION, admin))
        .andExpect(status().is(org.hamcrest.Matchers.not(200)));
    mockMvc
        .perform(delete(LOGS + "/1").header(HttpHeaders.AUTHORIZATION, admin))
        .andExpect(status().is(org.hamcrest.Matchers.not(200)));
  }

  private org.springframework.test.web.servlet.ResultActions changeRole(
      User actor, User target, String role) throws Exception {
    return mockMvc.perform(
        patch("/api/v1/admin/users/{id}/role-team", target.getId())
            .header(HttpHeaders.AUTHORIZATION, accounts.bearer(actor))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"role\":\"" + role + "\",\"team\":\"TECH\"}"));
  }

  private AuditLog onlyLogOf(User actor) {
    List<AuditLog> logs = logsOf(actor);
    assertThat(logs).hasSize(1);
    return logs.get(0);
  }

  private List<AuditLog> logsOf(User actor) {
    return auditLogRepository
        .findAll((r, q, b) -> b.equal(r.get("actorUserId"), actor.getId()), Pageable.unpaged())
        .getContent();
  }

  private long countAll() {
    return auditLogRepository.findAll((r, q, b) -> null, latest()).getTotalElements();
  }

  private static Pageable latest() {
    return org.springframework.data.domain.PageRequest.of(
        0, 1, org.springframework.data.domain.Sort.by("id").descending());
  }
}
