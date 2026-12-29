package inha.gdgoc.domain.semester.dto.response;

import inha.gdgoc.domain.semester.entity.SemesterRoster;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;

/**
 * 보존한 명단 한 줄.
 *
 * @param phoneNumber LEAD 이상과 HR팀에게만 준다. 그 외에는 null.
 * @param email LEAD 이상과 HR팀에게만 준다. 그 외에는 null.
 * @param recruitMemberId 부원 지원서. 여는 것은 LEAD 이상과 HR팀만 된다.
 */
public record SemesterRosterResponse(
    Long id,
    Long userId,
    Long recruitMemberId,
    String name,
    String studentId,
    String major,
    UserRole role,
    TeamType team,
    boolean isPayed,
    UserRole roleAfter,
    String phoneNumber,
    String email) {

    public static SemesterRosterResponse from(SemesterRoster row, boolean showContacts) {
        return new SemesterRosterResponse(
            row.getId(),
            row.getUserId(),
            row.getRecruitMemberId(),
            row.getName(),
            row.getStudentId(),
            row.getMajor(),
            row.getRole(),
            row.getTeam(),
            row.isPayed(),
            row.getRoleAfter(),
            showContacts ? row.getPhoneNumber() : null,
            showContacts ? row.getEmail() : null);
    }
}
