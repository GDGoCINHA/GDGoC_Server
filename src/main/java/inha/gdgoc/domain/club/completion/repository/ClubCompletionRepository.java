package inha.gdgoc.domain.club.completion.repository;

import inha.gdgoc.domain.club.completion.entity.ClubCompletion;
import inha.gdgoc.domain.club.completion.enums.ClubCompletionStatus;
import inha.gdgoc.domain.club.member.enums.ClubMemberStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClubCompletionRepository extends JpaRepository<ClubCompletion, Long> {

  Optional<ClubCompletion> findByClubId(Long clubId);

  /** 끝까지 남은 팀원으로 완주한 소모임. 중간에 나간 사람은 뺀다. */
  @Query(
      "select c from ClubCompletion c join fetch c.club club join fetch club.term term "
          + "where c.completionStatus = :status and exists ("
          + "select m.id from ClubMember m where m.club = club and m.user.id = :userId "
          + "and m.status = :memberStatus) "
          + "order by term.id desc, club.name")
  List<ClubCompletion> findAllByMember(
      @Param("userId") Long userId,
      @Param("status") ClubCompletionStatus status,
      @Param("memberStatus") ClubMemberStatus memberStatus);
}
