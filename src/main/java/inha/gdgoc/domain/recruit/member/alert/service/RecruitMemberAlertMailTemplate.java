package inha.gdgoc.domain.recruit.member.alert.service;

import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;

/** 알림 종류별 기본 문구. 운영진이 발송 화면에서 고쳐 보낸다. */
public record RecruitMemberAlertMailTemplate(String subject, String body) {

    private static final String RECRUITMENT_OPEN_BODY = """
            안녕하세요, GDGoC INHA입니다.

            기다려 주셔서 감사합니다. GDGoC INHA %s학기 부원 모집이 시작되었습니다.
            지금 아래 링크에서 지원하실 수 있습니다.

            지원 링크: https://gdgocinha.com/recruit/member

            아직 학번이 나오지 않은 신입생이라면 지원 페이지에서 학번 발급 알림을 신청해 주세요.

            기술을 통해 함께 성장하고, 더 나은 가치를 만들어갈 여러분의 지원을 기다리겠습니다.

            GDGoC INHA 운영진 드림
            """;

    private static final String STUDENT_ID_ISSUED_SUBJECT = "[GDGoC INHA] 2026학년도 신입생 정식 지원 안내";
    private static final String STUDENT_ID_ISSUED_BODY = """
            안녕하세요, GDGoC INHA입니다.

            먼저 인하대학교 입학을 진심으로 축하드립니다!
            그동안 학번이 나오지 않아 지원을 기다려 주셨던 신입생분들께 반가운 소식을 전해드립니다.

            어제부로 신입생 학번이 발급됨에 따라, 이제 정식으로 GDGoC INHA 지원이 가능해졌습니다. 알림 신청을 통해 보여주신 여러분의 열정을 지원서에 가득 담아주세요!

            지원 링크: https://gdgocinha.com/recruit/member

            기술을 통해 함께 성장하고, 더 나은 가치를 만들어갈 여러분의 지원을 기다리겠습니다.

            여러분과 함께 성장해나가는 커뮤니티, GDGoC INHA 운영진 드림
            """;

    public static RecruitMemberAlertMailTemplate of(
            RecruitMemberAlertType alertType, AdmissionSemester semester) {
        return switch (alertType) {
            case RECRUITMENT_OPEN -> new RecruitMemberAlertMailTemplate(
                    "[GDGoC INHA] %s학기 부원 모집 시작 안내".formatted(semester.label()),
                    RECRUITMENT_OPEN_BODY.formatted(semester.label()));
            case STUDENT_ID_ISSUED -> new RecruitMemberAlertMailTemplate(
                    STUDENT_ID_ISSUED_SUBJECT, STUDENT_ID_ISSUED_BODY);
        };
    }
}
