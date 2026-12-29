package inha.gdgoc.domain.admin.recruit.core.dto.response;

import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;

public record RecruitCoreInterviewerCandidateResponse(
    Long userId, String name, UserRole role, boolean admin, TeamType team) {

    public static RecruitCoreInterviewerCandidateResponse from(User user) {
        return new RecruitCoreInterviewerCandidateResponse(
            user.getId(), user.getName(), user.getUserRole(), user.isAdmin(), user.getTeam());
    }
}
