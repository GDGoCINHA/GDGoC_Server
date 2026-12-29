package inha.gdgoc.domain.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import inha.gdgoc.domain.auth.dto.GoogleUserInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class GoogleTokenVerifierTest {

  private final GoogleTokenVerifier verifier = new GoogleTokenVerifier("test-client-id");

  @Test
  void 인증된_인하대_계정이면_토큰의_값을_돌려준다() {
    GoogleUserInfo user = verifier.toUserInfo(payload("hong@inha.edu", true));

    assertThat(user.getSub()).isEqualTo("google-sub");
    assertThat(user.getEmail()).isEqualTo("hong@inha.edu");
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"hong@gmail.com", "hong@inha.edu.evil.com"})
  void 인하대_메일이_아니면_거절한다(String email) {
    assertThatThrownBy(() -> verifier.toUserInfo(payload(email, true)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("@inha.edu");
  }

  @Test
  void 인증되지_않은_이메일은_거절한다() {
    assertThatThrownBy(() -> verifier.toUserInfo(payload("hong@inha.edu", false)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", " ", "forged", "a.b.c"})
  void 토큰이_없거나_깨졌으면_거절한다(String idToken) {
    assertThatThrownBy(() -> verifier.verify(idToken))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("다시 로그인");
  }

  private static GoogleIdToken.Payload payload(String email, boolean verified) {
    GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
    payload.setSubject("google-sub");
    payload.setEmail(email);
    payload.setEmailVerified(verified);
    return payload;
  }
}
