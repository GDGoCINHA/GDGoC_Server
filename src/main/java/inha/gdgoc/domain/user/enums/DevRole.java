package inha.gdgoc.domain.user.enums;

/** 웹사이트 유지보수 권한. 직책({@link UserRole})과 별개이며 DB 에서만 바꾼다. */
public enum DevRole {
    /** 직책에 따른 권한만 갖는다. */
    GENERAL,
    /** 직책과 무관하게 최고 권한이다. */
    ADMIN
}
