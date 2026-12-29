package inha.gdgoc.domain.semester.dto.response;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import java.util.List;
import java.util.Map;

/**
 * 전환을 실행하면 일어날 일. 직접 지정하는 운영진은 반영하지 않은 값이다.
 *
 * @param rosterCount 지난 학기 명단으로 남길 인원
 * @param paidWithoutAccountCount 그중 회비를 냈지만 가입하지 않은 인원
 * @param demoted GUEST 가 될 인원 (지금 역할별)
 * @param kept 지금 역할을 유지할 인원 (ORGANIZER·ADMIN)
 * @param accepted 새 학기 운영진 합격자
 * @param undecidedCoreApplicationCount 아직 심사가 끝나지 않은 새 학기 운영진 지원서
 * @param closingClubTerms 닫힐 소모임 기수
 * @param unconfirmedClubCount 완주 여부를 확정하지 않은 소모임. 닫힌 뒤에는 확정할 수 없다.
 * @param pendingClubActivityCount 검토하지 않은 소모임 활동 기록. 닫힌 뒤에는 검토할 수 없다.
 */
public record SemesterTransitionPreviewResponse(
    CurrentSemesterResponse from,
    CurrentSemesterResponse to,
    long rosterCount,
    long paidWithoutAccountCount,
    Map<UserRole, Long> demoted,
    Map<UserRole, Long> kept,
    List<AcceptedStaff> accepted,
    long undecidedCoreApplicationCount,
    List<String> closingClubTerms,
    long unconfirmedClubCount,
    long pendingClubActivityCount) {

    /**
     * @param roleBefore 합격 전 역할. null 이면 기록이 없는 합격자다. 전환할 때 지정하지 않으면 명단에 지금 역할이 남는다.
     * @param roleAfter 전환 뒤 역할. 합격한 뒤 운영진이 직접 역할을 내린 사람은 GUEST 가 된다.
     */
    public record AcceptedStaff(
        Long userId, String name, TeamType team, UserRole roleBefore, UserRole roleAfter) {
    }
}
