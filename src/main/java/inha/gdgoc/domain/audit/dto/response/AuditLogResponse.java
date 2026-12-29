package inha.gdgoc.domain.audit.dto.response;

import inha.gdgoc.domain.audit.entity.AuditLog;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import java.time.Instant;

public record AuditLogResponse(
    Long id,
    Instant occurredAt,
    Long actorUserId,
    String actorName,
    UserRole actorRole,
    boolean actorAdmin,
    TeamType actorTeam,
    String action,
    String endpoint,
    String target,
    String detail,
    int status) {

  public static AuditLogResponse from(AuditLog log) {
    return new AuditLogResponse(
        log.getId(),
        log.getOccurredAt(),
        log.getActorUserId(),
        log.getActorName(),
        log.getActorRole(),
        log.isActorAdmin(),
        log.getActorTeam(),
        log.getAction(),
        log.getEndpoint(),
        log.getTarget(),
        log.getDetail(),
        log.getStatus());
  }
}
