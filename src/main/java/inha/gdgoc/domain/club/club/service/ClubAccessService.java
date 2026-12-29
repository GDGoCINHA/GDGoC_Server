package inha.gdgoc.domain.club.club.service;

import inha.gdgoc.domain.club.club.entity.Club;
import inha.gdgoc.domain.club.club.repository.ClubRepository;
import inha.gdgoc.domain.club.common.exception.ClubErrorCode;
import inha.gdgoc.domain.club.member.enums.ClubMemberStatus;
import inha.gdgoc.domain.club.member.repository.ClubMemberRepository;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.security.AccessGuard;
import inha.gdgoc.global.security.AccessGuard.AccessCondition;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 소모임 단위 권한 검사. B·C 가 서비스 첫 줄에서 부른다.
 *
 * <p>역할(MEMBER·CORE) 검사는 여기서 하지 않는다 — 컨트롤러의 {@code @Authorize} 가 한다. 여기는 「이 팀의 멤버인가 / 리더인가」처럼
 * 데이터로만 알 수 있는 것을 본다. 리더는 {@code users.role} 이 아니라 {@code club.leader_id} 다.
 *
 * <p>지난 학기(닫힌 기수) 소모임도 여기서 막는다. 운영진이 아니면 없는 것으로 보이고, 고치는 요청은 운영진도 409 를 받는다. 지난 학기
 * 멤버가 새 학기에 다시 가입해도 옛 소모임 권한이 살아나지 않게 하는 자리다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClubAccessService {

  private final ClubRepository clubRepository;
  private final ClubMemberRepository clubMemberRepository;
  private final AccessGuard accessGuard;

  /** 읽을 때 쓴다. 고칠 때는 {@link #getEditableClub} 을 쓴다. */
  public Club getClub(Long clubId) {
    return clubRepository
        .findById(clubId)
        .filter(club -> !club.getTerm().isClosed() || isViewerStaff())
        .orElseThrow(() -> new BusinessException(ClubErrorCode.CLUB_NOT_FOUND));
  }

  /** 고칠 때 쓴다. 지난 학기 소모임이면 운영진도 409. */
  public Club getEditableClub(Long clubId) {
    Club club = getClub(clubId);
    club.getTerm().requireOpen();
    return club;
  }

  public boolean isActiveMember(Long clubId, Long userId) {
    return clubMemberRepository.existsByClubIdAndUserIdAndStatus(
        clubId, userId, ClubMemberStatus.ACTIVE);
  }

  /** 활동 중인 멤버가 아니면 403. 쓰기 전에 부르므로 지난 학기 소모임이면 409. */
  public void requireActiveMember(Long clubId, Long userId) {
    getEditableClub(clubId);
    if (!isActiveMember(clubId, userId)) {
      throw new BusinessException(ClubErrorCode.NOT_CLUB_MEMBER);
    }
  }

  public boolean isLeader(Long clubId, Long userId) {
    return userId != null && userId.equals(getClub(clubId).getLeader().getId());
  }

  /** 리더가 아니면 403. 소모임이 없으면 404, 지난 학기 소모임이면 409 가 먼저 난다. */
  public Club requireLeader(Long clubId, Long userId) {
    Club club = getEditableClub(clubId);
    if (userId == null || !userId.equals(club.getLeader().getId())) {
      throw new BusinessException(ClubErrorCode.NOT_CLUB_LEADER);
    }
    return club;
  }

  /** 리더 또는 운영진. 운영진 여부는 컨트롤러가 역할로 판정해 넘긴다. */
  public Club requireLeaderOrStaff(Long clubId, Long userId, boolean staff) {
    return staff ? getEditableClub(clubId) : requireLeader(clubId, userId);
  }

  private boolean isViewerStaff() {
    return accessGuard.check(
        SecurityContextHolder.getContext().getAuthentication(),
        AccessCondition.atLeast(UserRole.CORE));
  }
}
