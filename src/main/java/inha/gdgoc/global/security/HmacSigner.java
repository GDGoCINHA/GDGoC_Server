package inha.gdgoc.global.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;

/** 짧은 수명 토큰에 붙이는 HMAC 서명. 토큰의 형식과 만료 판정은 쓰는 쪽이 정한다. */
@Slf4j
public final class HmacSigner {

  private static final String ALGORITHM = "HmacSHA256";
  private static final int GENERATED_SECRET_BYTES = 32;

  private final byte[] secret;
  private final int signatureLength;

  private HmacSigner(byte[] secret, int signatureLength) {
    this.secret = secret;
    this.signatureLength = signatureLength;
  }

  /**
   * 설정값이 비어 있으면 임의 키를 만들어 쓴다. 재시작하면 앞서 발급한 토큰이 무효가 되고, 서버를 여러 대로 늘리면 인스턴스마다 키가 달라져 검증이 실패한다. 그때는
   * 설정을 반드시 넣어야 한다.
   *
   * @param propertyName 로그에 남길 설정 이름
   * @param signatureLength 서명에서 앞의 몇 글자를 쓸지
   */
  public static HmacSigner create(
      String configuredSecret, String propertyName, int signatureLength) {
    if (configuredSecret == null || configuredSecret.isBlank()) {
      byte[] generated = new byte[GENERATED_SECRET_BYTES];
      new SecureRandom().nextBytes(generated);
      log.info("{} 이 없어 기동 시 임의 키를 생성했다. 단일 인스턴스에서만 유효하다.", propertyName);
      return new HmacSigner(generated, signatureLength);
    }
    return new HmacSigner(configuredSecret.getBytes(StandardCharsets.UTF_8), signatureLength);
  }

  public String sign(String payload) {
    try {
      Mac mac = Mac.getInstance(ALGORITHM);
      mac.init(new SecretKeySpec(secret, ALGORITHM));
      byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
      return Base64.getUrlEncoder()
          .withoutPadding()
          .encodeToString(raw)
          .substring(0, signatureLength);
    } catch (Exception e) {
      // HmacSHA256 은 모든 JDK 에 있다. 여기 오면 런타임이 이상한 것이다.
      throw new IllegalStateException("서명을 만들 수 없다", e);
    }
  }

  /** 걸린 시간으로 서명을 추측할 수 없도록 상수 시간으로 비교한다. */
  public boolean matches(String payload, String signature) {
    return MessageDigest.isEqual(
        signature.getBytes(StandardCharsets.UTF_8), sign(payload).getBytes(StandardCharsets.UTF_8));
  }
}
