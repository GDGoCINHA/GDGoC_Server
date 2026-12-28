package inha.gdgoc.domain.club.term.dto;

import inha.gdgoc.domain.club.club.entity.ClubTerm;
import java.math.BigDecimal;
import java.time.Instant;

/** {@code closedAt} 이 있으면 지난 학기 기수다. */
public record ClubTermResponse(Long id, String name, BigDecimal attendanceRatio, Instant closedAt) {

  public static ClubTermResponse from(ClubTerm term) {
    return new ClubTermResponse(
        term.getId(), term.getName(), term.getAttendanceRatio(), term.getClosedAt());
  }
}
