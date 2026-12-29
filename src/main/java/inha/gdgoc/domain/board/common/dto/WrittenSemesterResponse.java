package inha.gdgoc.domain.board.common.dto;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.service.SemesterTimeline;
import java.time.Instant;

/**
 * 글을 쓴 학기. 글은 학기가 지나도 남으므로 새 부원이 지난 안내를 지금 것으로 오해하지 않게 함께 준다.
 *
 * @param past 지난 학기에 쓴 글이면 true
 */
public record WrittenSemesterResponse(AdmissionSemester code, String label, boolean past) {

  public static WrittenSemesterResponse of(SemesterTimeline timeline, Instant createdAt) {
    AdmissionSemester semester = timeline.at(createdAt);
    return new WrittenSemesterResponse(semester, semester.label(), timeline.isPast(semester));
  }
}
