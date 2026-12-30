package inha.gdgoc.domain.recruit.member.alert.service;

import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlertSetting;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 운영진이 알림 종류마다 신청 창구를 열고 닫는다. */
@Service
@RequiredArgsConstructor
public class RecruitMemberAlertSettingService {

    private final RecruitMemberAlertSettingRepository settingRepository;

    @Transactional(readOnly = true)
    public boolean isEnabled(RecruitMemberAlertType alertType) {
        return settingRepository.findById(alertType).map(RecruitMemberAlertSetting::isEnabled).orElse(true);
    }

    @Transactional
    public void changeEnabled(RecruitMemberAlertType alertType, boolean enabled) {
        RecruitMemberAlertSetting setting = settingRepository.findById(alertType)
                .orElseGet(() -> RecruitMemberAlertSetting.enabled(alertType));
        setting.changeEnabled(enabled);
        settingRepository.save(setting);
    }
}
