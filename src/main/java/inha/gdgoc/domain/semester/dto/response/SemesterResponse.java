package inha.gdgoc.domain.semester.dto.response;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.enums.SemesterStatus;
import java.time.Instant;

/** @param rosterCount 보존한 명단 인원. 운영 중인 학기는 아직 명단이 없어 0 이다. */
public record SemesterResponse(
    AdmissionSemester code,
    String label,
    SemesterStatus status,
    Instant startedAt,
    Instant closedAt,
    long rosterCount) {

    public static SemesterResponse of(Semester semester, long rosterCount) {
        return new SemesterResponse(
            semester.getCode(),
            semester.getCode().label(),
            semester.getStatus(),
            semester.getStartedAt(),
            semester.getClosedAt(),
            rosterCount);
    }
}
