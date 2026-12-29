package inha.gdgoc.global.audit;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 지금 요청의 감사로그에 덧붙일 내용. 요청 밖(배치·테스트)에서 부르면 아무 일도 하지 않는다.
 *
 * <p>감사로그는 지울 수 없다. 이름·연락처 같은 개인정보를 넣지 말고 번호나 상태 값만 넣는다.
 */
public final class AuditDetail {

  private static final String CHANGES = AuditDetail.class.getName() + ".CHANGES";
  private static final String ACTOR = AuditDetail.class.getName() + ".ACTOR";
  private static final String NONE = "없음";

  private AuditDetail() {}

  /** 전후 값을 남긴다. 같으면 남기지 않는다. */
  public static void change(String label, Object before, Object after) {
    if (!text(before).equals(text(after))) {
      put(label, text(before) + " → " + text(after));
    }
  }

  @SuppressWarnings("unchecked")
  public static void put(String label, Object value) {
    RequestAttributes request = RequestContextHolder.getRequestAttributes();
    if (request == null) {
      return;
    }
    Map<String, String> changes =
        (Map<String, String>) request.getAttribute(CHANGES, RequestAttributes.SCOPE_REQUEST);
    if (changes == null) {
      changes = new LinkedHashMap<>();
      request.setAttribute(CHANGES, changes, RequestAttributes.SCOPE_REQUEST);
    }
    changes.put(label, text(value));
  }

  /** 로그인 전이라 토큰으로 알 수 없는 사람을 알려준다. 확인된 관리자 아이디만 넣는다. */
  public static void actor(String name) {
    RequestAttributes request = RequestContextHolder.getRequestAttributes();
    if (request != null) {
      request.setAttribute(ACTOR, name, RequestAttributes.SCOPE_REQUEST);
    }
  }

  static String currentActor() {
    RequestAttributes request = RequestContextHolder.getRequestAttributes();
    return request == null
        ? null
        : (String) request.getAttribute(ACTOR, RequestAttributes.SCOPE_REQUEST);
  }

  @SuppressWarnings("unchecked")
  static String currentText() {
    RequestAttributes request = RequestContextHolder.getRequestAttributes();
    if (request == null) {
      return null;
    }
    Map<String, String> changes =
        (Map<String, String>) request.getAttribute(CHANGES, RequestAttributes.SCOPE_REQUEST);
    return changes == null
        ? null
        : changes.entrySet().stream()
            .map(entry -> entry.getKey() + ": " + entry.getValue())
            .collect(Collectors.joining(", "));
  }

  private static String text(Object value) {
    return value == null ? NONE : value.toString();
  }
}
