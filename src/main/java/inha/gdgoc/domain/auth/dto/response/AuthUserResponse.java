package inha.gdgoc.domain.auth.dto.response;

import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AuthUserResponse {
    private Long id;
    private String name;
    private String email;
    /** 직책. 관리자 로그인 계정은 직책이 없어 null 이다. */
    private UserRole userRole;
    /** 직책과 별개인 최고 권한. */
    private boolean admin;
    private TeamType team;
    private User.MembershipStatus membershipStatus;
    private String image;

    public static AuthUserResponse from(User user) {
        if (user == null) {
            return null;
        }
        return AuthUserResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .userRole(user.getUserRole())
                .admin(user.isAdmin())
                .team(user.getTeam())
                .membershipStatus(user.getMembershipStatus())
                .image(user.getImage())
                .build();
    }

    public static AuthUserResponse admin(String loginId) {
        return AuthUserResponse.builder()
                .id(null)
                .name(loginId)
                .email(null)
                .userRole(null)
                .admin(true)
                .team(null)
                .membershipStatus(null)
                .image(null)
                .build();
    }
}
