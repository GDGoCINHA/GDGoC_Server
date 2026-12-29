package inha.gdgoc.domain.recruit.form.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 지원서 양식. 웹의 {@code src/types/recruitForm.ts} 와 같은 모양이라 함께 고쳐야 한다.
 *
 * <p>이름·학번 같은 기본 정보와 희망 팀, 파일 첨부는 다른 기능이 쓰는 값이라 여기 담지 않고 화면이 갖는다.
 */
public record RecruitFormPayload(
    /** 첫 단계에 보이는 안내. 비면 보이지 않는다. */
    @NotNull @Size(max = 10) List<@NotBlank(message = "빈 안내 문구가 있습니다.") @Size(max = 300) String> introNotes,
    @Valid @NotNull @Size(min = 1, max = 30, message = "질문은 1개 이상 30개 이하여야 합니다.")
        List<@NotNull RecruitFormQuestion> questions,
    /** 파일 첨부칸의 안내. 첨부칸이 있는 운영진 지원서에서만 쓴다. */
    @Size(max = 300) String attachmentNote,
    @Valid @NotNull @Size(min = 1, max = 5, message = "개인정보 안내는 1개 이상 5개 이하여야 합니다.")
        List<@NotNull RecruitPrivacyRow> privacy) {}
