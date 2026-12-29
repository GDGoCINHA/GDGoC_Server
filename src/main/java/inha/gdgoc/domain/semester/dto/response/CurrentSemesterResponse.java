package inha.gdgoc.domain.semester.dto.response;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;

public record CurrentSemesterResponse(AdmissionSemester code, String label) {

    public static CurrentSemesterResponse from(AdmissionSemester semester) {
        return new CurrentSemesterResponse(semester, semester.label());
    }
}
