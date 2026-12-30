package inha.gdgoc.domain.admin.recruit.member.dto.request;

import jakarta.validation.constraints.NotNull;

public record RecruitMemberAlertSettingRequest(@NotNull(message = "표시 여부는 필수입니다.") Boolean enabled) {
}
