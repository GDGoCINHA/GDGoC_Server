package inha.gdgoc.domain.audit;

import static org.assertj.core.api.Assertions.assertThat;

import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.audit.AuditAction;
import inha.gdgoc.global.security.annotation.Authorize;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** 운영진 API 를 새로 만들면서 감사로그를 빠뜨리지 못하게 한다. */
@ActiveProfiles("test")
@SpringBootTest
class AuditActionCoverageTest {

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  private RequestMappingHandlerMapping mappings;

  @Test
  void 운영진만_쓰는_변경_API_와_내려받기는_모두_감사로그에_남는다() {
    List<String> missing =
        mappings.getHandlerMethods().entrySet().stream()
            .filter(entry -> !entry.getValue().hasMethodAnnotation(AuditAction.class))
            .filter(entry -> isStaffOnly(entry.getKey(), entry.getValue()))
            .filter(entry -> isChange(entry.getKey()) || isDownload(entry.getKey()))
            .map(entry -> entry.getKey().toString())
            .sorted()
            .toList();

    assertThat(missing).as("@AuditAction 이 없는 운영진 API").isEmpty();
  }

  private static boolean isChange(RequestMappingInfo info) {
    return !Set.of(RequestMethod.GET).equals(info.getMethodsCondition().getMethods());
  }

  private static boolean isDownload(RequestMappingInfo info) {
    return paths(info).anyMatch(path -> path.contains("/export") || path.endsWith(".csv"));
  }

  private static boolean isStaffOnly(RequestMappingInfo info, HandlerMethod handler) {
    return paths(info).anyMatch(path -> path.startsWith("/api/v1/admin/"))
        || requiresStaff(handler);
  }

  private static boolean requiresStaff(HandlerMethod handler) {
    Authorize authorize = find(handler, Authorize.class);
    if (authorize != null) {
      return Arrays.stream(authorize.value())
          .allMatch(condition -> UserRole.hasAtLeast(condition.atLeast(), UserRole.CORE));
    }
    PreAuthorize preAuthorize = find(handler, PreAuthorize.class);
    return preAuthorize != null
        && Stream.of("CORE", "LEAD", "ORGANIZER", "ADMIN").anyMatch(preAuthorize.value()::contains)
        && Stream.of("GUEST", "MEMBER").noneMatch(preAuthorize.value()::contains);
  }

  private static <A extends java.lang.annotation.Annotation> A find(
      HandlerMethod handler, Class<A> type) {
    A onMethod = handler.getMethodAnnotation(type);
    return onMethod != null
        ? onMethod
        : AnnotatedElementUtils.findMergedAnnotation(handler.getBeanType(), type);
  }

  private static Stream<String> paths(RequestMappingInfo info) {
    return info.getPatternValues().stream();
  }
}
