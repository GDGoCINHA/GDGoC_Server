package inha.gdgoc.domain.user.enums;

import lombok.Getter;

/**
 * 직책과 권한 등급.
 *
 * <p>GUEST~ORGANIZER 는 직책이다. ADMIN 은 직책이 아니라 {@link DevRole} 이 주는 최고 권한 등급이라 users.user_role
 * 에 저장하지 않는다. 권한은 {@code User.getAuthority()} 로, 직책은 {@code User.getUserRole()} 로 읽는다. 분리하기 전에
 * 남은 학기 명단과 감사로그에는 ADMIN 이 있을 수 있다.
 */
@Getter
public enum UserRole {
    GUEST("GUEST"), MEMBER("MEMBER"), CORE("CORE"), LEAD("LEAD"), ORGANIZER("ORGANIZER"), ADMIN("ADMIN");

    private final String role;

    UserRole(String role) {
        this.role = role;
    }

    /**
     * 나(me)가 required 이상 권한인지
     */
    public static boolean hasAtLeast(UserRole me, UserRole required) {
        if (me == null || required == null) return false;
        return me.rank() >= required.rank();
    }

    /**
     * 역할 서열(낮음→높음). enum 순서 바뀌어도 여기만 수정하면 됨
     */
    public int rank() {
        return switch (this) {
            case GUEST -> 0;
            case MEMBER -> 1;
            case CORE -> 2;
            case LEAD -> 3;
            case ORGANIZER -> 4;
            case ADMIN -> 5;
        };
    }
}