package inha.gdgoc.domain.audit.entity;

import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** 운영진이 한 일 한 건. 추가만 되고 고치거나 지울 수 없다(DB 트리거가 거절한다). */
@Entity
@Table(name = "audit_log")
@Immutable
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class AuditLog {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  /** 관리자 로그인 계정이면 비어 있다. */
  @Column(name = "actor_user_id")
  private Long actorUserId;

  /** 그때의 이름. 책임을 확인하려는 기록이라 탈퇴해도 바꾸지 않는다. */
  @Column(name = "actor_name", nullable = false)
  private String actorName;

  /** 그때의 직책. 관리자 로그인 계정이면 비어 있다. ADMIN 을 직책에서 떼기 전 기록에는 ADMIN 이 있다. */
  @Enumerated(EnumType.STRING)
  @Column(name = "actor_role", length = 50)
  private UserRole actorRole;

  @Column(name = "actor_admin", nullable = false)
  private boolean actorAdmin;

  @Enumerated(EnumType.STRING)
  @Column(name = "actor_team", length = 50)
  private TeamType actorTeam;

  @Column(name = "action", nullable = false, length = 100)
  private String action;

  @Column(name = "endpoint", nullable = false)
  private String endpoint;

  /** 경로에 든 번호. 예: userId=12 */
  @Column(name = "target")
  private String target;

  /** 전후 값. 예: 역할: MEMBER → CORE */
  @Column(name = "detail", columnDefinition = "TEXT")
  private String detail;

  /** HTTP 응답 코드. 400 이상이면 거절되거나 실패한 시도다. */
  @Column(name = "status", nullable = false)
  private int status;
}
