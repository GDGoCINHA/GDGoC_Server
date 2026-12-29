package inha.gdgoc.domain.recruit.core.repository;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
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

    java.util.List<RecruitCoreApplication> findAllByUserIdAndResultStatus(Long userId, RecruitCoreResultStatus status);

    /** 이메일(소문자)이나 학번이 같은 지원서. 학번만 같은 사람은 호출한 쪽에서 이름까지 확인한다. */
    @Query("select a from RecruitCoreApplication a where a.resultStatus = :status "
        + "and (lower(a.email) in :emails or a.studentId in :studentIds)")
    java.util.List<RecruitCoreApplication> findAllByPeople(
        @Param("emails") java.util.Collection<String> emails,
        @Param("studentIds") java.util.Collection<String> studentIds,
        @Param("status") RecruitCoreResultStatus status);

    long countBySessionAndResultStatusIn(String session, java.util.Collection<RecruitCoreResultStatus> statuses);

    /** 심사 내용을 바꾸기 전에 잠가서 읽는다. 면접관 정원과 동의 수를 세는 동안 다른 요청이 끼어들지 못하게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from RecruitCoreApplication a where a.id = :id")
    java.util.Optional<RecruitCoreApplication> findByIdForUpdate(@Param("id") Long id);

    java.util.Optional<RecruitCoreApplication> findByIdAndUserId(Long id, Long userId);
}
