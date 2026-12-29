package inha.gdgoc.global.audit;

import inha.gdgoc.domain.audit.entity.AuditLog;
import inha.gdgoc.domain.audit.service.AuditLogService;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

/**
 * {@link AuditAction} 이 붙은 API 를 운영진이 부르면 결과까지 감사로그에 남긴다.
 *
 * <p>요청이 끝난 뒤에 남기므로 권한 검사에서 거절된 요청도 잡힌다. 요청 본문과 검색어는 남기지 않는다 — 지울 수 없는 로그에 개인정보가 들어간다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditInterceptor implements HandlerInterceptor {

  private static final String UNKNOWN_ACTOR = "확인되지 않은 계정";

  private final AuditLogService auditLogService;

  @Override
  public void afterCompletion(
      HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
    AuditAction action =
        handler instanceof HandlerMethod method
            ? method.getMethodAnnotation(AuditAction.class)
            : null;
    if (action == null) {
      return;
    }
    CustomUserDetails actor = currentUser();
    boolean staff = actor != null && UserRole.hasAtLeast(actor.getRole(), UserRole.CORE);
    if (!staff && !action.anonymous()) {
      return;
    }

    AuditLog.AuditLogBuilder entry =
        AuditLog.builder()
            .action(action.value())
            .endpoint(request.getMethod() + " " + pattern(request))
            .target(target(request))
            .detail(AuditDetail.currentText())
            .status(status(response, ex));
    if (staff) {
      entry
          .actorUserId(actor.getUserId())
          .actorRole(actor.getPosition())
          .actorAdmin(actor.isAdmin())
          .actorTeam(actor.getTeam());
    }
    try {
      auditLogService.record(entry, fallbackName(staff ? actor : null));
    } catch (RuntimeException e) {
      // 작업은 이미 끝났다. 되돌리지 않고 서버 로그에라도 같은 내용을 남긴다.
      log.error("[audit] 감사로그를 저장하지 못했습니다 - {}", entry, e);
    }
  }

  private static CustomUserDetails currentUser() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    return authentication != null && authentication.getPrincipal() instanceof CustomUserDetails user
        ? user
        : null;
  }

  /** 관리자 로그인 계정은 users 에 행이 없어 아이디를 이름으로 쓴다. 부원 계정의 username 은 이메일이라 쓰지 않는다. */
  private static String fallbackName(CustomUserDetails actor) {
    if (actor != null && actor.getUserId() == null) {
      return actor.getUsername();
    }
    String name = AuditDetail.currentActor();
    return name == null ? UNKNOWN_ACTOR : name;
  }

  private static String pattern(HttpServletRequest request) {
    return String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
  }

  @SuppressWarnings("unchecked")
  private static String target(HttpServletRequest request) {
    Map<String, String> variables =
        (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
    if (variables == null || variables.isEmpty()) {
      return null;
    }
    return variables.entrySet().stream()
        .map(entry -> entry.getKey() + "=" + entry.getValue())
        .collect(Collectors.joining(", "));
  }

  /** 예외가 여기까지 오면 응답 코드가 아직 정해지지 않았다. */
  private static int status(HttpServletResponse response, Exception ex) {
    if (ex == null) {
      return response.getStatus();
    }
    return ex instanceof AccessDeniedException
        ? HttpStatus.FORBIDDEN.value()
        : HttpStatus.INTERNAL_SERVER_ERROR.value();
  }
}
