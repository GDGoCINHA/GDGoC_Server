package inha.gdgoc.domain.recruit.member.alert.enums;

/** 무엇을 기다리는 알림인가. 같은 사람이 둘 다 신청할 수 있고, 메일도 따로 나간다. */
public enum RecruitMemberAlertType {
    /** 부원 모집이 열리기를 기다린다. 신입생·재학생 모두 신청한다. */
    RECRUITMENT_OPEN,
    /** 모집은 열렸지만 학번이 없어 지원하지 못하는 신입생이 학번 발급을 기다린다. */
    STUDENT_ID_ISSUED
}
