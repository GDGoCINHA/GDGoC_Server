package inha.gdgoc.support;

import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.config.jwt.TokenProvider;
import org.springframework.boot.test.context.TestComponent;

/** 역할별 계정을 만들어 실제 액세스 토큰을 발급한다. 인가 테스트가 필터까지 그대로 타게 하려는 것이다. */
@TestComponent
public class AccessTokens {

  private final UserRepository userRepository;
  private final TokenProvider tokenProvider;

  public AccessTokens(UserRepository userRepository, TokenProvider tokenProvider) {
    this.userRepository = userRepository;
    this.tokenProvider = tokenProvider;
  }

  public String bearer(UserRole role) {
    return bearer(save(role));
  }

  public String bearer(User user) {
    return "Bearer " + tokenProvider.createAccessToken(user, "test-session");
  }

  public User save(UserRole role) {
    String key = "token-" + role.name() + "-" + System.nanoTime();
    User user =
        userRepository.save(
            User.builder()
                .name("홍길동")
                .oauthSubject(key)
                .major("CSE")
                .studentId(key)
                .phoneNumber(key)
                .email(key + "@inha.edu")
                .build());
    user.changeRole(role);
    if (UserRole.hasAtLeast(role, UserRole.CORE)) {
      user.changeTeam(TeamType.TECH);
    }
    return userRepository.saveAndFlush(user);
  }
}
