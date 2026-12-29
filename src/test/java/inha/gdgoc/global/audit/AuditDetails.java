package inha.gdgoc.global.audit;

/** 서비스가 감사로그에 덧붙인 전후 값을 테스트에서 읽는다. */
public final class AuditDetails {

  private AuditDetails() {}

  public static String current() {
    return AuditDetail.currentText();
  }
}
