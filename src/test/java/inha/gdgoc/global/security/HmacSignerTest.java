package inha.gdgoc.global.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 서명이 바뀌면 이미 띄워 둔 QR 이 무효가 되므로 값을 고정해 둔다. */
class HmacSignerTest {

  private static final String SECRET = "test-secret";

  @Test
  @DisplayName("같은 키와 내용이면 정해진 서명이 나온다")
  void signsWithFixedValue() {
    assertThat(HmacSigner.create(SECRET, "test", 10).sign("42:1791367380")).isEqualTo("b-mCOU-Xo9");
    assertThat(HmacSigner.create(SECRET, "test", 12).sign("club-schedule:42:1791367380"))
        .isEqualTo("T7GAfzFUokyx");
  }

  @Test
  @DisplayName("내용이 다르면 서명이 맞지 않는다")
  void rejectsOtherPayload() {
    HmacSigner signer = HmacSigner.create(SECRET, "test", 10);

    assertThat(signer.matches("a", signer.sign("a"))).isTrue();
    assertThat(signer.matches("b", signer.sign("a"))).isFalse();
  }

  @Test
  @DisplayName("설정이 비어 있으면 만들 때마다 다른 키를 쓴다")
  void generatesSecretWhenBlank() {
    HmacSigner first = HmacSigner.create("", "test", 10);
    HmacSigner second = HmacSigner.create(null, "test", 10);

    assertThat(first.matches("a", first.sign("a"))).isTrue();
    assertThat(second.matches("a", first.sign("a"))).isFalse();
  }
}
