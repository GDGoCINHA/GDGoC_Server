package inha.gdgoc.domain.auth.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import inha.gdgoc.domain.auth.dto.GoogleUserInfo;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Collections;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 구글 ID 토큰으로 본인을 확인한다. 로그인과 회원가입이 같은 규칙을 쓴다.
 *
 * <p>인하대 메일만 받는다. 거절은 모두 {@link IllegalArgumentException} 이고 문구가 그대로 화면에 나간다.
 */
@Slf4j
@Component
public class GoogleTokenVerifier {

  private static final String ALLOWED_DOMAIN = "@inha.edu";

  private final GoogleIdTokenVerifier verifier;

  public GoogleTokenVerifier(@Value("${google.client-id}") String googleClientId) {
    this.verifier =
        new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), new GsonFactory())
            .setAudience(Collections.singletonList(googleClientId))
            .setIssuers(Arrays.asList("https://accounts.google.com", "accounts.google.com"))
            .build();
  }

  public GoogleUserInfo verify(String idToken) {
    return toUserInfo(verifiedPayload(idToken));
  }

  /** 서명이 맞는 토큰에서 우리 규칙을 확인한다. */
  GoogleUserInfo toUserInfo(GoogleIdToken.Payload payload) {
    String email = payload.getEmail();
    if (email == null || !email.endsWith(ALLOWED_DOMAIN)) {
      log.warn("허용되지 않은 도메인의 구글 계정");
      throw new IllegalArgumentException("인하대학교(@inha.edu) 계정만 이용 가능합니다.");
    }
    if (!Boolean.TRUE.equals(payload.getEmailVerified())) {
      throw new IllegalArgumentException("이메일 인증을 마친 구글 계정만 이용 가능합니다.");
    }
    return buildGoogleUserInfo(payload);
  }

  private GoogleIdToken.Payload verifiedPayload(String idToken) {
    if (!hasText(idToken)) {
      throw new IllegalArgumentException("구글 인증 정보가 없습니다. 다시 로그인해 주세요.");
    }

    GoogleIdToken verified;
    try {
      verified = verifier.verify(idToken);
    } catch (GeneralSecurityException | IOException | IllegalArgumentException e) {
      // 형식이 깨진 토큰은 라이브러리가 IllegalArgumentException 을 던진다. 그 문구는 내보내지 않는다.
      log.warn("Google token verification failed: {}", e.getClass().getSimpleName());
      throw new IllegalArgumentException("구글 인증을 확인하지 못했습니다. 다시 로그인해 주세요.", e);
    }
    if (verified == null) {
      throw new IllegalArgumentException("구글 인증이 만료됐거나 올바르지 않습니다. 다시 로그인해 주세요.");
    }
    return verified.getPayload();
  }

  private GoogleUserInfo buildGoogleUserInfo(GoogleIdToken.Payload payload) {
    String fullName = (String) payload.get("name");
    String givenName = (String) payload.get("given_name");
    String familyName = (String) payload.get("family_name");

    NameParts parts = deriveNameParts(fullName);

    String resolvedGiven = hasText(givenName) ? givenName : parts.givenName();
    String resolvedFamily = hasText(familyName) ? familyName : parts.familyName();

    return GoogleUserInfo.builder()
        .sub(payload.getSubject())
        .email(payload.getEmail())
        .name(fullName)
        .givenName(resolvedGiven)
        .familyName(resolvedFamily)
        .picture((String) payload.get("picture"))
        .build();
  }

  private NameParts deriveNameParts(String rawName) {
    if (!hasText(rawName)) {
      return new NameParts("", "");
    }
    String trimmed = rawName.trim();

    if (trimmed.contains(" ")) {
      String[] tokens = trimmed.split("\\s+");
      if (tokens.length == 1) {
        return new NameParts("", tokens[0]);
      }
      String given = tokens[tokens.length - 1];
      String family = String.join(" ", Arrays.copyOf(tokens, tokens.length - 1)).trim();
      return new NameParts(family, given);
    }

    if (trimmed.length() >= 2) {
      return new NameParts(trimmed.substring(0, 1), trimmed.substring(1));
    }

    return new NameParts(trimmed, "");
  }

  private static boolean hasText(String value) {
    return value != null && !value.isBlank();
  }

  private record NameParts(String familyName, String givenName) {}
}
