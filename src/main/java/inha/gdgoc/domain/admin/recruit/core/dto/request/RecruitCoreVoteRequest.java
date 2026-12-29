package inha.gdgoc.domain.admin.recruit.core.dto.request;

import inha.gdgoc.domain.recruit.core.enums.RecruitCoreVote;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RecruitCoreVoteRequest(
    @NotNull(message = "합격 동의 여부를 골라 주세요.") RecruitCoreVote vote,
    @NotBlank(message = "판단 이유를 입력해 주세요.")
        @Size(max = 1000, message = "판단 이유는 1000자까지 쓸 수 있습니다.") String comment) {}
