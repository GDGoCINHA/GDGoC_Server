package inha.gdgoc.domain.recruit.member.dto.response;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.service.CurrentStaffService.CurrentStaff;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;

/**
 * 부원 지원서 없이 이번 학기 명단에 드는 운영진.
 *
 * @param autoAssigned 이번 학기 운영진 지원에 합격한 것이 아니라 지정되었거나 이어서 하는 사람인지
 */
public record StaffMemberResponse(
    Long userId,
    String name,
    String phoneNumber,
    String major,
    String studentId,
    AdmissionSemester semester,
    UserRole role,
    boolean admin,
    TeamType team,
    boolean autoAssigned,
    boolean isPayed
) {

    public static StaffMemberResponse from(CurrentStaff staff, AdmissionSemester semester, boolean isPayed) {
        User user = staff.user();
        return new StaffMemberResponse(
            user.getId(),
            user.getName(),
            user.getPhoneNumber(),
            user.getMajor(),
            user.getStudentId(),
            semester,
            user.getUserRole(),
            user.isAdmin(),
            user.getTeam(),
            staff.autoAssigned(),
            isPayed);
    }
}
