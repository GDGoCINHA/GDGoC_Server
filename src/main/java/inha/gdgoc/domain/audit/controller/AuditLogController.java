package inha.gdgoc.domain.audit.controller;

import inha.gdgoc.domain.audit.dto.response.AuditLogResponse;
import inha.gdgoc.domain.audit.service.AuditLogService;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.dto.response.ApiResponse;
import inha.gdgoc.global.dto.response.PageMeta;
import inha.gdgoc.global.security.annotation.Authorize;
import inha.gdgoc.global.security.annotation.Condition;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 감사로그 열람. LEAD 이상만 본다. 수정·삭제 API 는 만들지 않는다. */
@RestController
@RequestMapping("/api/v1/admin/audit-logs")
@RequiredArgsConstructor
@Validated
@Authorize(@Condition(atLeast = UserRole.LEAD))
public class AuditLogController {

  private final AuditLogService auditLogService;

  @GetMapping
  public ResponseEntity<ApiResponse<List<AuditLogResponse>, PageMeta>> list(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      @RequestParam(required = false) String actor,
      @RequestParam(required = false) String action,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "50") @Min(1) @Max(200) int size) {
    Page<AuditLogResponse> result = auditLogService.find(from, to, actor, action, page, size);
    return ResponseEntity.ok(
        ApiResponse.ok("AUDIT_LOG_LIST_RETRIEVED", result.getContent(), PageMeta.of(result)));
  }
}
