package inha.gdgoc.domain.recruit.member.alert.repository;

import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlertSetting;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecruitMemberAlertSettingRepository
        extends JpaRepository<RecruitMemberAlertSetting, RecruitMemberAlertType> {
}
