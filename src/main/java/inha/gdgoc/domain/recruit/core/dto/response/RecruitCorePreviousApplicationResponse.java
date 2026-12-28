package inha.gdgoc.domain.recruit.core.dto.response;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import java.time.Instant;

/** 재지원자가 같은 회차의 앞 차수에 냈던 지원서. 내용은 id 로 따로 조회한다. */
public record RecruitCorePreviousApplicationResponse(
    Long applicationId,
    int round,
    String team,
    RecruitCoreResultStatus resultStatus,
    Instant createdAt
) {

    public static RecruitCorePreviousApplicationResponse from(RecruitCoreApplication application) {
        return new RecruitCorePreviousApplicationResponse(
            application.getId(),
            application.getRound(),
            application.getTeam(),
            application.getResultStatus(),
            application.getCreatedAt()
        );
    }
}
