package inha.gdgoc.domain.recruit.form.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 약관동의 단계에 보이는 개인정보 수집 안내 한 칸. */
public record RecruitPrivacyRow(
    @NotBlank(message = "개인정보 안내의 구분을 입력해 주세요.") @Size(max = 100) String category,
    @NotEmpty(message = "개인정보 처리 목적을 입력해 주세요.") @Size(max = 10) List<@NotBlank @Size(max = 200) String> purposes,
    @NotBlank(message = "개인정보 수집 항목을 입력해 주세요.") @Size(max = 500) String fields,
    @NotBlank(message = "개인정보 보유 기간을 입력해 주세요.") @Size(max = 200) String retention) {}
