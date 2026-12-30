package inha.gdgoc.domain.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.auth.entity.AdminCredential;
import inha.gdgoc.domain.auth.repository.AdminCredentialRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 관리자 비밀번호를 무제한으로 대입할 수 없는지 본다. Redis 는 횟수만 세는 대역으로 바꾼다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminLoginLimitTest {

  private static final String LOGIN_ID = "limit-test-admin";
  private static final String PASSWORD = "correct-password";
  private static final String WRONG = "wrong-password";

  @Autowired private MockMvc mockMvc;
  @Autowired private AdminCredentialRepository adminCredentialRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @MockitoBean private StringRedisTemplate redisTemplate;

  private final Map<String, Long> counts = new HashMap<>();

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() {
    adminCredentialRepository.save(
        AdminCredential.builder()
            .loginId(LOGIN_ID)
            .passwordHash(passwordEncoder.encode(PASSWORD))
            .enabled(true)
            .build());

    given(redisTemplate.opsForValue()).willReturn(Mockito.mock(ValueOperations.class));
    given(redisTemplate.execute(any(RedisScript.class), anyList(), any(Object[].class)))
        .willAnswer(
            call -> counts.merge(((List<String>) call.getArgument(1)).get(0), 1L, Long::sum));
    given(redisTemplate.delete(anyString()))
        .willAnswer(call -> counts.remove(call.<String>getArgument(0)) != null);
  }

  @Test
  void 같은_곳에서_다섯_번_틀리면_맞는_비밀번호도_막는다() throws Exception {
    for (int i = 0; i < 5; i++) {
      login("10.0.0.1", LOGIN_ID, WRONG).andExpect(status().isUnauthorized());
    }

    login("10.0.0.1", LOGIN_ID, PASSWORD)
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.message").value("로그인 시도가 너무 많습니다. 15분 뒤에 다시 시도해 주세요."));
  }

  @Test
  void 한_곳이_막혀도_다른_곳에서는_로그인할_수_있다() throws Exception {
    for (int i = 0; i < 100; i++) {
      login("10.0.0.1", LOGIN_ID, WRONG);
    }

    login("10.0.0.2", LOGIN_ID, PASSWORD).andExpect(status().isOk());
  }

  @Test
  void 주소를_바꿔_가며_시도해도_계정_단위로_막는다() throws Exception {
    for (int i = 0; i < 50; i++) {
      login("10.0.1." + i, LOGIN_ID, WRONG).andExpect(status().isUnauthorized());
    }

    login("10.0.2.1", LOGIN_ID, PASSWORD).andExpect(status().isTooManyRequests());
  }

  @Test
  void 로그인에_성공하면_그_주소의_횟수를_지운다() throws Exception {
    for (int round = 0; round < 2; round++) {
      for (int i = 0; i < 4; i++) {
        login("10.0.0.1", LOGIN_ID, WRONG).andExpect(status().isUnauthorized());
      }
      login("10.0.0.1", LOGIN_ID, PASSWORD).andExpect(status().isOk());
    }
  }

  @Test
  void 없는_아이디와_틀린_비밀번호를_구분해_알려주지_않는다() throws Exception {
    String message = "관리자 아이디 또는 비밀번호가 올바르지 않습니다.";

    login("10.0.0.1", LOGIN_ID, WRONG)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value(message));
    login("10.0.0.1", "no-such-admin", WRONG)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value(message));
  }

  // 없는 API 의 경로를 열어 두면 나중에 그 이름으로 만든 API 가 만들자마자 공개된다.
  @Test
  void 쓰지_않는_test_경로는_공개가_아니다() throws Exception {
    mockMvc.perform(get("/api/v1/test/anything")).andExpect(status().isUnauthorized());
  }

  private ResultActions login(String ip, String adminId, String password) throws Exception {
    return mockMvc.perform(
        post("/api/v1/auth/admin/login")
            .with(
                request -> {
                  request.setRemoteAddr(ip);
                  return request;
                })
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"adminId\":\"" + adminId + "\",\"password\":\"" + password + "\"}"));
  }
}
