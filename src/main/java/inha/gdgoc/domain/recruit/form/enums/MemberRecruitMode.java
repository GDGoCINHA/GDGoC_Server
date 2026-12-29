package inha.gdgoc.domain.recruit.form.enums;

/** 부원 모집을 화면에 어떻게 보여줄지. 지원 창구를 여닫는 것은 모집 기간이고 이 값이 아니다. */
public enum MemberRecruitMode {
    /** 날짜 대신 「상시 모집」. */
    ALWAYS,
    /** 모집 기간의 날짜. */
    PERIOD
}
