package inha.gdgoc.domain.manito;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.support.AccessTokens;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 마니또 관리는 CORE 이상만 한다. 참가자 학번과 배정이 담긴다. 참가자가 쓰는 /manito/verify 는 공개로 남는다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Import(AccessTokens.class)
@Transactional
class ManitoSecurityTest {

  private static final String ADMIN = "/api/v1/admin/manito";

  @Autowired private MockMvc mockMvc;
  @Autowired private AccessTokens accessTokens;

  @Test
  void sessions_requireLogin() throws Exception {
    mockMvc.perform(get(ADMIN + "/sessions")).andExpect(status().isUnauthorized());
  }

  @ParameterizedTest
  @EnumSource(value = UserRole.class, names = {"GUEST", "MEMBER"})
  void managing_isForbiddenBelowCore(UserRole role) throws Exception {
    String bearer = accessTokens.bearer(role);
    mockMvc
        .perform(get(ADMIN + "/sessions").header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post(ADMIN + "/sessions")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"x\",\"title\":\"x\"}"))
        .andExpect(status().isForbidden());
    for (String path : new String[] {"/upload", "/upload-encrypted"}) {
      mockMvc
          .perform(
              multipart(ADMIN + path)
                  .file("file", "a,b".getBytes())
                  .param("sessionCode", "x")
                  .header(HttpHeaders.AUTHORIZATION, bearer))
          .andExpect(status().isForbidden());
    }
  }

  @Test
  void sessions_areAllowedForCore() throws Exception {
    mockMvc
        .perform(
            get(ADMIN + "/sessions")
                .header(HttpHeaders.AUTHORIZATION, accessTokens.bearer(UserRole.CORE)))
        .andExpect(status().isOk());
  }
}
