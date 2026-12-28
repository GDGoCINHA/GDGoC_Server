package inha.gdgoc.domain.recruit.core.dto;

/**
 * 지금 지원서를 받는 모집.
 *
 * @param session 모집 회차(예: 2027-1)
 * @param round 같은 회차 안의 차수. 1차 모집이면 1.
 */
public record RecruitCoreRoundInfo(String session, int round) {
}
