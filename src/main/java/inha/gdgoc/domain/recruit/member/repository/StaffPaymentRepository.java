package inha.gdgoc.domain.recruit.member.repository;

import inha.gdgoc.domain.recruit.member.entity.StaffPayment;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StaffPaymentRepository extends JpaRepository<StaffPayment, Long> {

    Optional<StaffPayment> findBySemesterAndUserId(AdmissionSemester semester, Long userId);

    @Query("select p.userId from StaffPayment p where p.semester = :semester")
    Set<Long> findPaidUserIds(@Param("semester") AdmissionSemester semester);
}
