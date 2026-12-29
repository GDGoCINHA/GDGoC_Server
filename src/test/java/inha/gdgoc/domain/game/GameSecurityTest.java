package inha.gdgoc.domain.game;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.support.AccessTokens;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 게임 API 의 인증 경계. 행사장에서 로그인 없이 하는 제출·조회만 공개이고, 점수를 모두 지우거나 문제를 넣는 것은 CORE 이상이다.
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Import(AccessTokens.class)
@Transactional
class GameSecurityTest {

  private static final String RESET = "/api/v1/game/rythm8beat/scores/all";
  private static final String QUESTIONS = "/api/v1/game/questions";

  @Autowired private MockMvc mockMvc;
  @Autowired private AccessTokens accessTokens;

  @Test
  void resettingScores_requiresLogin() throws Exception {
    mockMvc.perform(delete(RESET)).andExpect(status().isUnauthorized());
  }

  @Test
  void addingQuestion_requiresLogin() throws Exception {
    mockMvc
        .perform(post(QUESTIONS).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isUnauthorized());
  }

  @ParameterizedTest
  @EnumSource(value = UserRole.class, names = {"GUEST", "MEMBER"})
  void managing_isForbiddenBelowCore(UserRole role) throws Exception {
    String bearer = accessTokens.bearer(role);
    mockMvc
        .perform(delete(RESET).header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post(QUESTIONS)
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void resettingScores_isAllowedForCore() throws Exception {
    mockMvc
        .perform(delete(RESET).header(HttpHeaders.AUTHORIZATION, accessTokens.bearer(UserRole.CORE)))
        .andExpect(status().isOk());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/api/v1/game/questions",
        "/api/v1/game/mbti/result/stats",
        "/api/v1/game/bingo/boards",
        "/api/v1/game/rythm8beat/ranking"
      })
  void reading_staysPublic(String path) throws Exception {
    mockMvc.perform(get(path)).andExpect(status().isOk());
  }

  @Test
  void submittingScore_staysPublic() throws Exception {
    // 빈 본문은 검증에서 400 으로 끝난다. 401 이 아니라는 것이 요점이다.
    mockMvc
        .perform(
            post("/api/v1/game/rythm8beat/scores")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isBadRequest());
  }
}
