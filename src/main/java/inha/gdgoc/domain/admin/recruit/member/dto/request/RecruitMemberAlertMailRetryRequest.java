package inha.gdgoc.domain.admin.recruit.member.dto.request;

import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import jakarta.validation.constraints.NotNull;

public record RecruitMemberAlertMailRetryRequest(
        @NotNull(message = "발송할 학기는 필수입니다.") AdmissionSemester semester,
        @NotNull(message = "알림 종류는 필수입니다.") RecruitMemberAlertType alertType
) {
}
