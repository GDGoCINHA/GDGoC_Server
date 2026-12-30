package inha.gdgoc.domain.admin.recruit.member.dto.response;

import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlert;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertMailStatus;
import java.time.Instant;

/** 모집 알림 신청자 한 명. {@code mailStatus} 가 없으면 아직 보내지 않았다. */
public record RecruitMemberAlertSubscriberResponse(
        Long id,
        String name,
        String phoneNumber,
        String email,
        Instant createdAt,
        RecruitMemberAlertMailStatus mailStatus
) {
    public static RecruitMemberAlertSubscriberResponse of(
            RecruitMemberAlert alert, RecruitMemberAlertMailStatus mailStatus) {
        return new RecruitMemberAlertSubscriberResponse(
                alert.getId(),
                alert.getName(),
                alert.getPhoneNumber(),
                alert.getEmail(),
                alert.getCreatedAt(),
                mailStatus);
    }
}
