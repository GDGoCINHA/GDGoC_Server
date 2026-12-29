package inha.gdgoc.domain.admin.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.config.jwt.TokenProvider;
import inha.gdgoc.support.AccessTokens;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** ADMIN 은 직책과 별개다. 직책이 무엇이든 최고 권한이고, 직책은 그대로 보인다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Import(AccessTokens.class)
@Transactional
class AdminPositionTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private AccessTokens accounts;
  @Autowired private UserRepository userRepository;
  @Autowired private TokenProvider tokenProvider;
  @MockitoBean private StringRedisTemplate redisTemplate;

  @ParameterizedTest
  @EnumSource(value = UserRole.class, names = "ADMIN", mode = EnumSource.Mode.EXCLUDE)
  void ADMIN_은_직책이_무엇이든_최고_권한이고_직책은_그대로_보인다(UserRole position) throws Exception {
    String token = accounts.bearer(accounts.saveAdmin(position));

    mockMvc
        .perform(get("/api/v1/auth/ADMIN").header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(jsonPath("$.data.userRole").value(position.name()))
        .andExpect(jsonPath("$.data.admin").value(true));
  }

  @Test
  void ADMIN_이_아닌_ORGANIZER_는_ADMIN_권한이_없다() throws Exception {
    mockMvc
        .perform(
            get("/api/v1/auth/ADMIN")
                .header(HttpHeaders.AUTHORIZATION, accounts.bearer(UserRole.ORGANIZER)))
        .andExpect(status().isForbidden());
  }

  @ParameterizedTest
  @CsvSource({"ORGANIZER,GUEST", "ORGANIZER,LEAD", "LEAD,GUEST", "LEAD,CORE", "CORE,GUEST"})
  void 직책이_더_낮은_ADMIN_이라도_다른_운영진이_바꿀_수_없다(UserRole editor, UserRole position)
      throws Exception {
    User admin = accounts.saveAdmin(position);
    admin.changeTeam(TeamType.TECH);

    changeRole(accounts.bearer(editor), admin, "role-team", UserRole.MEMBER)
        .andExpect(status().isForbidden());
    changeRole(accounts.bearer(editor), admin, "role", UserRole.MEMBER)
        .andExpect(status().isForbidden());

    assertThat(admin.getUserRole()).isEqualTo(position);
  }

  @ParameterizedTest
  @CsvSource({"role-team", "role"})
  void ADMIN_은_본인과_다른_ADMIN_의_직책을_바꾸고_ADMIN_은_유지된다(String path) throws Exception {
    User me = accounts.saveAdmin(UserRole.GUEST);
    User other = accounts.saveAdmin(UserRole.ORGANIZER);

    for (User target : List.of(me, other)) {
      changeRole(accounts.bearer(me), target, path, UserRole.LEAD).andExpect(status().isOk());

      User changed = userRepository.findById(target.getId()).orElseThrow();
      assertThat(changed.getUserRole()).isEqualTo(UserRole.LEAD);
      assertThat(changed.getAuthority()).isEqualTo(UserRole.ADMIN);
    }
  }

  @ParameterizedTest
  @CsvSource({"role-team", "role"})
  void ADMIN_도_API_로는_ADMIN_을_줄_수_없다(String path) throws Exception {
    User target = accounts.save(UserRole.LEAD);

    changeRole(accounts.bearer(UserRole.ADMIN), target, path, UserRole.ADMIN)
        .andExpect(status().isForbidden());

    assertThat(target.isAdmin()).isFalse();
    assertThatThrownBy(() -> target.changeRole(UserRole.ADMIN))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 유저_목록은_직책과_ADMIN_을_따로_준다() throws Exception {
    User admin = accounts.saveAdmin(UserRole.LEAD);

    mockMvc
        .perform(
            get("/api/v1/admin/users")
                .param("q", admin.getEmail())
                .param("role", "LEAD")
                .param("sort", "userRole")
                .header(HttpHeaders.AUTHORIZATION, accounts.bearer(UserRole.CORE)))
        .andExpect(jsonPath("$.data.content[0].userRole").value("LEAD"))
        .andExpect(jsonPath("$.data.content[0].admin").value(true));
  }

  @Test
  void 관리자_로그인_계정은_직책_없이_ADMIN_이다() throws Exception {
    mockMvc
        .perform(
            get("/api/v1/auth/me")
                .header(
                    HttpHeaders.AUTHORIZATION,
                    "Bearer " + tokenProvider.createAdminAccessToken(1L, "root", "sid")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.userRole").isEmpty())
        .andExpect(jsonPath("$.data.admin").value(true));
  }

  @Test
  void 탈퇴하면_ADMIN_도_사라진다() {
    User admin = accounts.saveAdmin(UserRole.LEAD);

    admin.withdraw(java.time.Instant.now());

    assertThat(admin.getAuthority()).isEqualTo(UserRole.GUEST);
  }

  private ResultActions changeRole(String bearer, User target, String path, UserRole role)
      throws Exception {
    return mockMvc.perform(
        patch("/api/v1/admin/users/{id}/" + path, target.getId())
            .header(HttpHeaders.AUTHORIZATION, bearer)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"role\":\"" + role + "\"}"));
  }
}
