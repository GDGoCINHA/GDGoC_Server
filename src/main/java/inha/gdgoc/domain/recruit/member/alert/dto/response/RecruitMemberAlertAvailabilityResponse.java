package inha.gdgoc.domain.recruit.member.alert.dto.response;

import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;

/** 지금 신청받는 알림. 운영진이 창구를 닫았으면 {@code alertType} 이 없다. */
public record RecruitMemberAlertAvailabilityResponse(RecruitMemberAlertType alertType) {
}
