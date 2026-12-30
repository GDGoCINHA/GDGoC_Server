package inha.gdgoc.domain.recruit.member.alert.entity;

import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 알림 종류별 신청 창구를 열지. 저장된 행이 없으면 열려 있는 것으로 본다. */
@Entity
@Table(name = "recruit_member_alert_setting")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecruitMemberAlertSetting extends BaseEntity {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "alert_type", nullable = false, length = 30)
    private RecruitMemberAlertType alertType;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    public static RecruitMemberAlertSetting enabled(RecruitMemberAlertType alertType) {
        RecruitMemberAlertSetting setting = new RecruitMemberAlertSetting();
        setting.alertType = alertType;
        setting.enabled = true;
        return setting;
    }

    public void changeEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
