package inha.gdgoc.domain.club.term.dto;

import java.util.List;

/**
 * 학기를 전환하면 닫힐 기수와, 닫히기 전에 마쳐야 할 일.
 *
 * @param closingTerms 닫힐 기수 이름
 * @param unconfirmedClubs 완주 여부를 확정하지 않은 공개 소모임 수
 * @param pendingActivities 검토를 기다리는 활동 기록 수
 */
public record ClubTermRollOverPreview(
    List<String> closingTerms, long unconfirmedClubs, long pendingActivities) {}
