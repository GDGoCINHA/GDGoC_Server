package inha.gdgoc.domain.semester.repository;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.enums.SemesterStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterRepository extends JpaRepository<Semester, AdmissionSemester> {

    Optional<Semester> findByStatus(SemesterStatus status);

    List<Semester> findAllByOrderByCodeDesc();

    /** 전환이 끼어들지 못하게 잡는다. 같은 잠금을 잡은 요청끼리는 서로 기다리지 않는다. */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select s from Semester s where s.status = :status")
    Optional<Semester> findByStatusForShare(@Param("status") SemesterStatus status);

    /** 전환할 때 잡는다. 역할을 바꾸는 다른 요청이 끝나기를 기다린다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Semester s where s.status = :status")
    Optional<Semester> findByStatusForUpdate(@Param("status") SemesterStatus status);
}
