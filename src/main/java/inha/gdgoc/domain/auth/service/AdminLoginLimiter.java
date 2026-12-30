package inha.gdgoc.domain.auth.service;

import inha.gdgoc.domain.auth.exception.AuthErrorCode;
import inha.gdgoc.global.exception.BusinessException;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

/**
 * 관리자 로그인 시도 횟수를 제한한다.
 *
 * <p>주소별 제한이 먼저다. 계정별로만 막으면 아무나 일부러 틀려서 진짜 관리자를 잠글 수 있다. 다만 주소는
 * X-Forwarded-For 로 꾸밀 수 있으므로, 주소를 바꿔 가며 대입하는 것은 넉넉한 계정별 제한이 막는다.
 */
@Component
@RequiredArgsConstructor
public class AdminLoginLimiter {

  static final int MAX_ATTEMPTS_PER_ADDRESS = 5;
  static final int MAX_ATTEMPTS_PER_ACCOUNT = 50;
  static final Duration WINDOW = Duration.ofMinutes(15);

  private static final String ADDRESS_KEY = "ADMIN_LOGIN:ADDRESS:";
  private static final String ACCOUNT_KEY = "ADMIN_LOGIN:ACCOUNT:";

  /** 세기와 만료 설정을 한 번에 한다. 나눠 하면 그 사이에 서버가 죽었을 때 만료 없는 키가 남아 영영 막힌다. */
  private static final RedisScript<Long> COUNT_ATTEMPT =
      RedisScript.of(
          """
          local count = redis.call('INCR', KEYS[1])
          if count == 1 then
            redis.call('PEXPIRE', KEYS[1], ARGV[1])
          end
          return count
          """,
          Long.class);

  private final StringRedisTemplate redisTemplate;

  /** 비밀번호를 확인하기 전에 부른다. 확인한 뒤에 세면 동시에 보낸 요청이 제한을 넘는다. */
  public void countAttempt(String address, String loginId) {
    // 막힌 주소의 요청은 계정 횟수에 넣지 않는다. 넣으면 한 곳에서 계정을 잠글 수 있다.
    requireWithinLimit(ADDRESS_KEY + address, MAX_ATTEMPTS_PER_ADDRESS);
    requireWithinLimit(ACCOUNT_KEY + loginId, MAX_ATTEMPTS_PER_ACCOUNT);
  }

  public void clearAddress(String address) {
    redisTemplate.delete(ADDRESS_KEY + address);
  }

  private void requireWithinLimit(String key, int maxAttempts) {
    Long count =
        redisTemplate.execute(COUNT_ATTEMPT, List.of(key), String.valueOf(WINDOW.toMillis()));
    if (count == null || count > maxAttempts) {
      throw new BusinessException(AuthErrorCode.TOO_MANY_LOGIN_ATTEMPTS);
    }
  }
}
