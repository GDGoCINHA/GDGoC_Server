package inha.gdgoc.domain.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthControllerTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private UserRepository userRepository;
  @MockitoBean private StringRedisTemplate redisTemplate;

  private ValueOperations<String, String> valueOperations;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() {
    valueOperations = Mockito.mock(ValueOperations.class);
    given(redisTemplate.opsForValue()).willReturn(valueOperations);
  }

  @Test
  void 구글_토큰_없이는_가입할_수_없다() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupBody("")))
        .andExpect(status().isBadRequest());

    assertThat(userRepository.findByEmailIgnoreCase("someone@inha.edu")).isEmpty();
  }

  @Test
  void 형식이_깨진_구글_토큰으로는_가입할_수_없다() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupBody("\"idToken\":\"forged\",")))
        .andExpect(status().isBadRequest());

    assertThat(userRepository.findByEmailIgnoreCase("someone@inha.edu")).isEmpty();
  }

  @Test
  void 만료된_리프레시_토큰은_403_이다() throws Exception {
    given(valueOperations.get(anyString())).willReturn(null);

    refresh().andExpect(status().isForbidden());
  }

  // 403 이면 웹이 로그인 만료로 보고 로그아웃한다. 저장소 장애는 만료가 아니다.
  @Test
  void 세션_저장소_장애는_로그인_만료로_응답하지_않는다() throws Exception {
    given(valueOperations.get(anyString())).willThrow(new RedisConnectionFailureException("down"));

    refresh().andExpect(status().is5xxServerError());
  }

  private org.springframework.test.web.servlet.ResultActions refresh() throws Exception {
    return mockMvc.perform(
        post("/api/v1/auth/refresh")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"refreshToken\":\"rt\"}"));
  }

  private static String signupBody(String idTokenField) {
    return "{"
        + idTokenField
        + "\"oauthSubject\":\"sub\",\"email\":\"someone@inha.edu\",\"name\":\"홍길동\","
        + "\"studentId\":\"12209999\",\"phoneNumber\":\"01099990000\",\"major\":\"컴퓨터공학과\"}";
  }
}
