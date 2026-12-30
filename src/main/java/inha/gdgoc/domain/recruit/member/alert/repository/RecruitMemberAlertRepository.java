package inha.gdgoc.domain.recruit.member.alert.repository;

import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlert;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecruitMemberAlertRepository extends JpaRepository<RecruitMemberAlert, Long> {

    boolean existsByPhoneNumberAndSemesterAndAlertType(
            String phoneNumber, AdmissionSemester semester, RecruitMemberAlertType alertType);

    boolean existsBySemesterAndAlertTypeAndEmail(
            AdmissionSemester semester, RecruitMemberAlertType alertType, String email);

    Page<RecruitMemberAlert> findBySemesterAndAlertTypeOrderByIdDesc(
            AdmissionSemester semester, RecruitMemberAlertType alertType, Pageable pageable);

    @Modifying
    @Query("DELETE FROM RecruitMemberAlert a WHERE a.semester = :semester AND a.alertType = :alertType")
    int deleteAllBySemesterAndAlertType(
            @Param("semester") AdmissionSemester semester,
            @Param("alertType") RecruitMemberAlertType alertType);
}
