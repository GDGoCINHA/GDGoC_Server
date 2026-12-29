package inha.gdgoc.support;

import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.DevRole;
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

  /** ADMIN 을 주면 직책이 GUEST 인 ADMIN 을 만든다. 직책 없이도 최고 권한이어야 하기 때문이다. */
  public User save(UserRole role) {
    return role == UserRole.ADMIN ? saveAdmin(UserRole.GUEST) : save(role, false);
  }

  public User saveAdmin(UserRole position) {
    return save(position, true);
  }

  private User save(UserRole role, boolean admin) {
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
                .devRole(admin ? DevRole.ADMIN : DevRole.GENERAL)
                .build());
    user.changeRole(role);
    if (UserRole.hasAtLeast(role, UserRole.CORE)) {
      user.changeTeam(TeamType.TECH);
    }
    return userRepository.saveAndFlush(user);
  }
}
