package inha.gdgoc.domain.user.dto.response;

import inha.gdgoc.domain.club.completion.dto.response.CompletedClubResponse;
import inha.gdgoc.domain.semester.dto.response.ActivitySemesterResponse;
import inha.gdgoc.domain.semester.dto.response.CurrentSemesterResponse;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import java.util.List;

public record UserProfileResponse(
        Long id,
        String name,
        String email,
        String studentId,
        String major,
        String phoneNumber,
        UserRole userRole,
        boolean admin,
        TeamType team,
        User.MembershipStatus membershipStatus,
        String image,
        // 최신 학기가 먼저 온다. 지난 학기는 그때의 역할과 팀이다.
        List<ActivitySemesterResponse> activitySemesters,
        List<CompletedClubResponse> completedClubs,
        // 지난 학기 부원이 이번 학기에 아직 지원하지 않았으면 이번 학기, 아니면 null.
        CurrentSemesterResponse reapplySemester,
        // 이번 학기 운영진 지원에 합격하지 않고 지정되었거나 이어서 하는 운영진인지.
        boolean autoAssignedStaff
) {

    public static UserProfileResponse from(
            User user,
            List<ActivitySemesterResponse> activitySemesters,
            List<CompletedClubResponse> completedClubs,
            CurrentSemesterResponse reapplySemester,
            boolean autoAssignedStaff
    ) {
        return new UserProfileResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getStudentId(),
                user.getMajor(),
                user.getPhoneNumber(),
                user.getUserRole(),
                user.isAdmin(),
                user.getTeam(),
                user.getMembershipStatus(),
                user.getImage(),
                activitySemesters,
                completedClubs,
                reapplySemester,
                autoAssignedStaff
        );
    }
}
