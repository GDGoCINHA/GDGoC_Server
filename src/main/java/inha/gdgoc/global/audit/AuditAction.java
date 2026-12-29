package inha.gdgoc.global.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 운영진(CORE 이상)이 이 API 를 부르면 감사로그에 남긴다. 거절되거나 실패한 요청도 남는다.
 *
 * <p>운영진만 쓰는 변경 API 에는 반드시 붙인다. 빠뜨리면 AuditActionCoverageTest 가 실패한다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditAction {

  /** 감사로그 화면에 그대로 보이는 이름. 예: "유저 탈퇴 처리" */
  String value();

  /** 로그인 전에 부르는 API 도 남긴다. 관리자 로그인에만 쓴다. */
  boolean anonymous() default false;
}
