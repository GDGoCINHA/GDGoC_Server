package inha.gdgoc.domain.recruit.core.repository;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RecruitCoreApplicationRepository extends JpaRepository<RecruitCoreApplication, Long>,
    JpaSpecificationExecutor<RecruitCoreApplication> {
    Page<RecruitCoreApplication> findByNameContainingIgnoreCase(String name, Pageable pageable);

    /** 한 회차에 낸 모든 차수의 지원서. 최신 차수가 먼저 온다. */
    java.util.List<RecruitCoreApplication> findAllByUserIdAndSessionOrderByRoundDescIdDesc(Long userId, String session);

    java.util.Optional<RecruitCoreApplication> findByIdAndUserId(Long id, Long userId);
}
