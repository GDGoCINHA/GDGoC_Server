package inha.gdgoc.domain.recruit.form.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** 선형 배율과 별점의 범위. 별점은 1부터 시작한다. */
public record RecruitScale(
    @Min(value = 0, message = "척도는 0 또는 1부터 시작합니다.")
        @Max(value = 1, message = "척도는 0 또는 1부터 시작합니다.") int min,
    @Min(value = 2, message = "척도는 2 이상 10 이하로 끝나야 합니다.")
        @Max(value = 10, message = "척도는 2 이상 10 이하로 끝나야 합니다.") int max,
    @Size(max = 50, message = "척도 설명은 50자까지 쓸 수 있습니다.") String minLabel,
    @Size(max = 50, message = "척도 설명은 50자까지 쓸 수 있습니다.") String maxLabel) {}
