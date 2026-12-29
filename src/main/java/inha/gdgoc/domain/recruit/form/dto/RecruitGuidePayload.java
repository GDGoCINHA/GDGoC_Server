package inha.gdgoc.domain.recruit.form.dto;

import inha.gdgoc.domain.recruit.form.enums.MemberRecruitMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 모집 화면의 안내 문구. 웹의 {@code src/types/recruitForm.ts} 와 같은 모양이라 함께 고쳐야 한다.
 *
 * <p>날짜는 담지 않는다. 날짜는 모집 일정({@code RecruitScheduleNotice})이 갖는다.
 */
public record RecruitGuidePayload(
    @Valid @NotNull MemberRecruit memberRecruit,
    @Valid @NotNull Fee fee,
    /** 톡방 초대 안내. */
    @NotNull @Size(max = 10) List<@NotBlank(message = "빈 안내 문구가 있습니다.") @Size(max = 300) String> chatNotes,
    @NotNull @Size(max = 10) List<@NotBlank(message = "빈 안내 문구가 있습니다.") @Size(max = 300) String> coreInterviewNotes,
    @NotNull @Size(max = 10) List<@NotBlank(message = "빈 안내 문구가 있습니다.") @Size(max = 300) String> coreActivityNotes) {

    public record MemberRecruit(
        @NotNull(message = "부원 모집 표시 방식을 선택해 주세요.") MemberRecruitMode mode,
        /** 합류 방식. 랜딩과 지원 선택 화면에 짧게 붙는다. 예: 면접 없이 지원서로 합류. */
        @NotBlank(message = "부원 합류 방식을 입력해 주세요.") @Size(max = 60) String joinNote,
        /** 지원서의 일정 안내 단계에 보이는 설명. */
        @NotBlank(message = "부원 일정 안내를 입력해 주세요.") @Size(max = 300) String scheduleNote) {}

    /** 회비 안내. 계좌를 잘못 적으면 돈이 엉뚱한 곳으로 가므로 웹이 저장 전에 한 번 더 묻는다. */
    public record Fee(
        @NotBlank(message = "회비를 입력해 주세요.") @Size(max = 50) String amount,
        @NotBlank(message = "입금 계좌를 입력해 주세요.") @Size(max = 150) String account,
        @NotNull @Size(max = 10) List<@NotBlank(message = "빈 안내 문구가 있습니다.") @Size(max = 300) String> notes,
        @Size(max = 300) String footnote) {}
}
