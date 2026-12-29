package inha.gdgoc.domain.admin.recruit.core.dto.request;

import inha.gdgoc.domain.recruit.core.enums.RecruitCoreReviewNoteKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RecruitCoreReviewNoteCreateRequest(
    @NotNull RecruitCoreReviewNoteKind kind,
    @Size(max = 500, message = "질문은 500자까지 쓸 수 있습니다.") String question,
    @NotBlank(message = "내용을 입력해 주세요.")
        @Size(max = 3000, message = "내용은 3000자까지 쓸 수 있습니다.") String content) {}
