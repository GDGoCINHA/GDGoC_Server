package inha.gdgoc.domain.admin.recruit.member.controller.message;

public final class RecruitMemberAlertAdminMessage {

    public static final String ALERT_OVERVIEW_RETRIEVED = "모집 알림 현황을 조회했습니다.";
    public static final String ALERT_SETTING_UPDATED = "모집 알림 신청 표시 여부를 변경했습니다.";
    public static final String ALERT_MAIL_TEMPLATE_RETRIEVED = "모집 알림 메일 문구를 조회했습니다.";
    public static final String ALERT_MAIL_ENQUEUED = "모집 알림 메일을 발송 대기열에 넣었습니다.";
    public static final String ALERT_MAIL_FAILED_RETRIED = "실패한 모집 알림 메일을 다시 대기열에 넣었습니다.";
    public static final String ALERT_SUBSCRIBERS_RETRIEVED = "모집 알림 신청자를 조회했습니다.";
    public static final String ALERT_SUBSCRIBERS_DELETED = "모집 알림 신청자를 삭제했습니다.";

    private RecruitMemberAlertAdminMessage() {
    }
}
