package inha.gdgoc.domain.recruit.form.dto;

import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 지원서 질문 하나.
 *
 * <p>{@code id} 는 답변을 잇는 열쇠라 문구를 고쳐도 그대로 둔다. 유형과 맞지 않는 칸은 비운다 — 어느 칸이
 * 필요한지는 {@code RecruitFormValidator} 가 본다.
 */
public record RecruitFormQuestion(
    @NotNull @Pattern(regexp = "^[A-Za-z0-9_-]{1,40}$", message = "질문 ID 형식이 올바르지 않습니다.") String id,
    @NotNull(message = "답변 유형을 선택해 주세요.") RecruitQuestionType type,
    @NotBlank(message = "질문을 입력해 주세요.") @Size(max = 200, message = "질문은 200자까지 쓸 수 있습니다.") String label,
    @Size(max = 500, message = "설명은 500자까지 쓸 수 있습니다.") String helpText,
    boolean required,
    @Size(max = 50, message = "선택지는 50개까지 만들 수 있습니다.")
        List<@NotBlank(message = "빈 선택지가 있습니다.")
            @Size(max = 100, message = "선택지는 100자까지 쓸 수 있습니다.") String> options,
    @Min(value = 1, message = "글자 수는 1 이상이어야 합니다.")
        @Max(value = 3000, message = "글자 수는 3000 이하여야 합니다.") Integer maxLength,
    @Min(value = 1, message = "최대 선택 수는 1 이상이어야 합니다.") Integer maxSelections,
    /** 선택지 밖의 답을 직접 적을 수 있는지. */
    boolean allowOther,
    @Size(max = 20, message = "행은 20개까지 만들 수 있습니다.")
        List<@NotBlank(message = "빈 행이 있습니다.")
            @Size(max = 100, message = "행은 100자까지 쓸 수 있습니다.") String> rows,
    @Valid RecruitScale scale,
    @Valid RecruitTimeSlots timeSlots,
    @Min(value = 1, message = "파일은 1개 이상 받아야 합니다.")
        @Max(value = 5, message = "파일은 5개까지 받을 수 있습니다.") Integer maxFiles) {}
