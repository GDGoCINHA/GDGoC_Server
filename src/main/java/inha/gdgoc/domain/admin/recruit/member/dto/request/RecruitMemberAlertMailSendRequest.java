package inha.gdgoc.domain.admin.recruit.member.dto.request;

import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RecruitMemberAlertMailSendRequest(
        @NotNull(message = "발송할 학기는 필수입니다.")
        AdmissionSemester semester,

        @NotNull(message = "알림 종류는 필수입니다.")
        RecruitMemberAlertType alertType,

        @NotBlank(message = "메일 제목은 필수입니다.")
        @Size(max = 200, message = "메일 제목은 200자 이하여야 합니다.")
        String subject,

        @NotBlank(message = "메일 본문은 필수입니다.")
        @Size(max = 5000, message = "메일 본문은 5000자 이하여야 합니다.")
        String body
) {
}
