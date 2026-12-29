package inha.gdgoc.domain.audit.service;

import inha.gdgoc.domain.audit.dto.response.AuditLogResponse;
import inha.gdgoc.domain.audit.entity.AuditLog;
import inha.gdgoc.domain.audit.repository.AuditLogRepository;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditLogService {

  private static final ZoneId KST = ZoneId.of("Asia/Seoul");
  private static final int MAX_LENGTH = 255;

  private final AuditLogRepository auditLogRepository;
  private final UserRepository userRepository;

  /**
   * 한 건을 남긴다. 본 작업이 되돌려져도 시도한 기록은 남도록 따로 커밋한다.
   *
   * @param fallbackName users 에 없는 계정(관리자 로그인)에 쓸 이름
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void record(AuditLog.AuditLogBuilder entry, String fallbackName) {
    AuditLog draft = entry.occurredAt(Instant.now()).actorName(fallbackName).build();
    if (draft.getActorUserId() != null) {
      userRepository
          .findById(draft.getActorUserId())
          .map(User::getName)
          .ifPresent(entry::actorName);
    }
    auditLogRepository.save(entry.target(cut(draft.getTarget())).build());
  }

  /** 최신순. 조건은 비우면 걸지 않고, 날짜는 한국 시간으로 그날을 모두 포함한다. */
  @Transactional(readOnly = true)
  public Page<AuditLogResponse> find(
      LocalDate from, LocalDate to, String actor, String action, int page, int size) {
    return auditLogRepository
        .findAll(
            matching(from, to, actor, action),
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "occurredAt", "id")))
        .map(AuditLogResponse::from);
  }

  private static Specification<AuditLog> matching(
      LocalDate from, LocalDate to, String actor, String action) {
    return (root, query, builder) -> {
      List<Predicate> conditions = new ArrayList<>();
      if (from != null) {
        conditions.add(
            builder.greaterThanOrEqualTo(
                root.get("occurredAt"), from.atStartOfDay(KST).toInstant()));
      }
      if (to != null) {
        conditions.add(
            builder.lessThan(root.get("occurredAt"), to.plusDays(1).atStartOfDay(KST).toInstant()));
      }
      if (hasText(actor)) {
        conditions.add(builder.like(builder.lower(root.get("actorName")), contains(actor), '\\'));
      }
      if (hasText(action)) {
        conditions.add(builder.like(builder.lower(root.get("action")), contains(action), '\\'));
      }
      return builder.and(conditions.toArray(Predicate[]::new));
    };
  }

  private static boolean hasText(String value) {
    return value != null && !value.isBlank();
  }

  private static String contains(String keyword) {
    String escaped = keyword.trim().toLowerCase(Locale.ROOT).replaceAll("([\\\\%_])", "\\\\$1");
    return "%" + escaped + "%";
  }

  private static String cut(String value) {
    return value == null || value.length() <= MAX_LENGTH ? value : value.substring(0, MAX_LENGTH);
  }
}
