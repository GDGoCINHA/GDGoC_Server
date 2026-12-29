package inha.gdgoc.domain.admin.recruit.core.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 서류 통과. 판단한 이유를 함께 남긴다. */
public record RecruitCoreInterviewStartRequest(
    @NotBlank(message = "판단 메모를 입력해 주세요.")
        @Size(max = 2000, message = "메모는 2000자까지 쓸 수 있습니다.") String note) {}
