package inha.gdgoc.domain.semester.dto.response;

import inha.gdgoc.domain.user.enums.UserRole;
import java.util.Map;

/** @param rolesAfter 명단에 남은 계정의 전환 뒤 역할별 인원 */
public record SemesterTransitionResponse(
    CurrentSemesterResponse from,
    CurrentSemesterResponse to,
    long rosterCount,
    Map<UserRole, Long> rolesAfter) {
}
