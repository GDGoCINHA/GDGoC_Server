package inha.gdgoc.domain.recruit.form.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 운영진 지원서에서 한 팀을 희망한 사람에게만 묻는 질문. 묻지 않는 팀이면 비어 있다. */
public record RecruitTeamFormPayload(
    @Valid @NotNull @Size(max = 20, message = "팀 질문은 20개까지 만들 수 있습니다.")
        List<@NotNull RecruitFormQuestion> questions) {}
