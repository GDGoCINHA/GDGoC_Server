package inha.gdgoc.domain.admin.recruit.core.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 운영진 모집 회차(예: 2027-1)와 차수 변경. */
public record RecruitCoreRoundUpdateRequest(
    @NotNull @Pattern(regexp = "20\\d{2}-[12]", message = "회차는 2027-1 형식으로 입력해 주세요.") String session,
    @NotNull @Min(1) @Max(9) Integer round
) {
}
