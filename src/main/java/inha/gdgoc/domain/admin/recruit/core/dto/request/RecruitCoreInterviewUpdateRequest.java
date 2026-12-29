package inha.gdgoc.domain.admin.recruit.core.dto.request;

import inha.gdgoc.domain.admin.recruit.core.service.RecruitCoreInterviewPanel;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Set;

/** 면접 정보 전체. 일시·장소·안내는 지원자에게도 보이고, 면접관은 보이지 않는다. 정하지 않은 칸은 비운다. */
public record RecruitCoreInterviewUpdateRequest(
    Instant interviewAt,
    @Size(max = 200, message = "장소는 200자까지 쓸 수 있습니다.") String location,
    @Size(max = 500, message = "안내는 500자까지 쓸 수 있습니다.") String notice,
    @NotNull
        @Size(max = RecruitCoreInterviewPanel.MAX_INTERVIEWERS, message = "면접관은 {max}명까지 정할 수 있습니다.")
        Set<@NotNull Long> interviewerIds) {}
