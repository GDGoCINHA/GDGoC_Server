package inha.gdgoc.domain.recruit.core.dto.response;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import java.time.Instant;

/**
 * 지원자 본인이 보는 지원 현황.
 *
 * <p>면접관, 댓글, 투표, 판단 메모는 싣지 않는다. 지원자에게는 언제나 비공개다.
 */
public record RecruitCoreMyApplicationResponse(
    Long applicationId,
    String session,
    int round,
    String team,
    RecruitCoreResultStatus resultStatus,
    /** 서류를 통과했는지. 불합격이 서류에서인지 면접 뒤인지 가른다. */
    boolean documentPassed,
    Instant interviewAt,
    String interviewLocation,
    String interviewNotice,
    Instant createdAt,
    Instant updatedAt
) {

    public static RecruitCoreMyApplicationResponse from(RecruitCoreApplication application) {
        return new RecruitCoreMyApplicationResponse(
            application.getId(),
            application.getSession(),
            application.getRound(),
            application.getTeam(),
            application.getResultStatus(),
            application.getDocumentPassedAt() != null,
            application.getInterviewAt(),
            application.getInterviewLocation(),
            application.getInterviewNotice(),
            application.getCreatedAt(),
            application.getUpdatedAt()
        );
    }
}
