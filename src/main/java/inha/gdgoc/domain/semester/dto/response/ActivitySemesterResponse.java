package inha.gdgoc.domain.semester.dto.response;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;

/** 활동한 학기와 그때의 역할·팀. */
public record ActivitySemesterResponse(AdmissionSemester code, String label, UserRole role, TeamType team) {

    public static ActivitySemesterResponse of(AdmissionSemester semester, UserRole role, TeamType team) {
        return new ActivitySemesterResponse(semester, semester.label(), role, team);
    }
}
