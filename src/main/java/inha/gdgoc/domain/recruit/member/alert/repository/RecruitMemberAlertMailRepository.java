package inha.gdgoc.domain.recruit.member.alert.repository;

import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlertMail;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecruitMemberAlertMailRepository extends JpaRepository<RecruitMemberAlertMail, Long> {

    @Query(
            value = """
            SELECT *
            FROM recruit_member_alert_mail
            WHERE status = 'PENDING'
              AND next_attempt_at <= NOW()
            ORDER BY next_attempt_at ASC, id ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """,
            nativeQuery = true
    )
    List<RecruitMemberAlertMail> findPendingBatchForUpdate(@Param("batchSize") int batchSize);

    Optional<RecruitMemberAlertMail> findTopBySemesterAndAlertTypeOrderByCreatedAtDesc(
            AdmissionSemester semester, RecruitMemberAlertType alertType);

    @Modifying
    @Query(
            """
            UPDATE RecruitMemberAlertMail m
               SET m.status = inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertMailStatus.PENDING,
                   m.attemptCount = 0,
                   m.nextAttemptAt = :now
             WHERE m.semester = :semester
               AND m.alertType = :alertType
               AND m.status = inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertMailStatus.FAILED
            """
    )
    int retryFailed(
            @Param("semester") AdmissionSemester semester,
            @Param("alertType") RecruitMemberAlertType alertType,
            @Param("now") Instant now);

    List<RecruitMemberAlertMail> findBySemesterAndAlertTypeAndEmailIn(
            AdmissionSemester semester, RecruitMemberAlertType alertType, Collection<String> emails);

    @Modifying
    @Query(
            """
            DELETE FROM RecruitMemberAlertMail m
             WHERE m.semester = :semester AND m.alertType = :alertType AND m.email = :email
            """
    )
    void deleteBySemesterAndAlertTypeAndEmail(
            @Param("semester") AdmissionSemester semester,
            @Param("alertType") RecruitMemberAlertType alertType,
            @Param("email") String email);

    @Modifying
    @Query("DELETE FROM RecruitMemberAlertMail m WHERE m.semester = :semester AND m.alertType = :alertType")
    void deleteAllBySemesterAndAlertType(
            @Param("semester") AdmissionSemester semester,
            @Param("alertType") RecruitMemberAlertType alertType);
}
