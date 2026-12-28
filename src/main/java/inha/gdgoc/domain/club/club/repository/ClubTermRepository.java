package inha.gdgoc.domain.club.club.repository;

import inha.gdgoc.domain.club.club.entity.ClubTerm;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClubTermRepository extends JpaRepository<ClubTerm, Long> {

  /** 기수에는 날짜가 없으므로 「가장 최근」 = 가장 나중에 만든 기수다. */
  Optional<ClubTerm> findTopByOrderByIdDesc();

  /** 지금 운영 중인 기수. */
  Optional<ClubTerm> findTopByClosedAtIsNullOrderByIdDesc();

  List<ClubTerm> findAllByClosedAtIsNullOrderById();

  /** 완주 여부를 확정하지 않은 공개 소모임 수. */
  @Query(
      "select count(c) from Club c where c.term.id in :termIds "
          + "and c.status in (inha.gdgoc.domain.club.club.enums.ClubStatus.ACTIVE, inha.gdgoc.domain.club.club.enums.ClubStatus.ENDED) "
          + "and not exists (select 1 from ClubCompletion cc where cc.club = c and cc.completionStatus <> "
          + "inha.gdgoc.domain.club.completion.enums.ClubCompletionStatus.IN_PROGRESS)")
  long countUnconfirmedClubs(@Param("termIds") Collection<Long> termIds);

  /** 검토를 기다리는 활동 기록 수. */
  @Query(
      "select count(a) from ClubActivity a where a.club.term.id in :termIds "
          + "and a.status = inha.gdgoc.domain.club.activity.enums.ClubActivityStatus.PENDING")
  long countPendingActivities(@Param("termIds") Collection<Long> termIds);
}
