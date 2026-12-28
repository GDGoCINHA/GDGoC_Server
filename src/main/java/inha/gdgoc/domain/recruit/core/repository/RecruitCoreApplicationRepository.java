package inha.gdgoc.domain.recruit.core.repository;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecruitCoreApplicationRepository extends JpaRepository<RecruitCoreApplication, Long>,
    JpaSpecificationExecutor<RecruitCoreApplication> {
    Page<RecruitCoreApplication> findByNameContainingIgnoreCase(String name, Pageable pageable);

    /** 한 회차에 낸 모든 차수의 지원서. 최신 차수가 먼저 온다. */
    java.util.List<RecruitCoreApplication> findAllByUserIdAndSessionOrderByRoundDescIdDesc(Long userId, String session);

    @Query("select a from RecruitCoreApplication a join fetch a.user where a.session = :session and a.resultStatus = :status")
    java.util.List<RecruitCoreApplication> findAllWithUser(
        @Param("session") String session, @Param("status") RecruitCoreResultStatus status);

    long countBySessionAndResultStatusIn(String session, java.util.Collection<RecruitCoreResultStatus> statuses);

    java.util.Optional<RecruitCoreApplication> findByIdAndUserId(Long id, Long userId);
}
