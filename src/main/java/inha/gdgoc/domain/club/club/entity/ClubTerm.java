package inha.gdgoc.domain.club.club.entity;

import inha.gdgoc.domain.club.common.exception.ClubErrorCode;
import inha.gdgoc.global.entity.BaseEntity;
import inha.gdgoc.global.exception.BusinessException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 기수. 날짜는 없다 — 활동 기간은 소모임마다 둔다.
 */
@Entity
@Table(name = "club_term")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ClubTerm extends BaseEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "name", nullable = false, length = 100)
  private String name;

  @Column(name = "attendance_ratio", nullable = false, precision = 3, scale = 2)
  private BigDecimal attendanceRatio;

  /** 학기를 전환할 때 닫는다. 닫힌 기수의 소모임은 운영진만 읽고, 아무도 고치지 못한다. */
  @Column(name = "closed_at")
  private Instant closedAt;

  public static ClubTerm create(String name, BigDecimal attendanceRatio) {
    ClubTerm term = new ClubTerm();
    term.name = name;
    term.attendanceRatio = attendanceRatio;
    return term;
  }

  public boolean isClosed() {
    return closedAt != null;
  }

  public void close(Instant now) {
    this.closedAt = now;
  }

  /** 닫힌 기수면 409. */
  public void requireOpen() {
    if (isClosed()) {
      throw new BusinessException(ClubErrorCode.TERM_CLOSED);
    }
  }

  /** null 인 항목은 건드리지 않는다. 비율을 바꾸면 이 기수 모든 팀의 필요 참석 인원이 다시 계산된다. */
  public void update(String name, BigDecimal attendanceRatio) {
    if (name != null) this.name = name;
    if (attendanceRatio != null) this.attendanceRatio = attendanceRatio;
  }
}
