package inha.gdgoc.domain.semester.repository;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.entity.SemesterRoster;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterRosterRepository extends JpaRepository<SemesterRoster, Long> {

    List<SemesterRoster> findAllBySemesterAndRoleIn(AdmissionSemester semester, Collection<UserRole> roles);

    /** 명단이 있는 학기들. */
    @Query("select distinct r.semester from SemesterRoster r")
    List<AdmissionSemester> findSemesters();

    /** [학기, 인원] */
    @Query("select r.semester, count(r) from SemesterRoster r group by r.semester")
    List<Object[]> countBySemester();

    /**
     * 역할이 높은 순, 이름순. {@code q} 에는 null 을 넘기지 않는다 — PostgreSQL 이 타입 없는 null 문자열을
     * bytea 로 받아 lower(bytea) 오류를 낸다.
     */
    @Query("""
        select r from SemesterRoster r
        where r.semester = :semester
          and (lower(r.name) like lower(concat('%', :q, '%')) or r.studentId like concat('%', :q, '%'))
          and (:role is null or r.role = :role)
          and (:team is null or r.team = :team)
        order by case r.role
                when inha.gdgoc.domain.user.enums.UserRole.ADMIN then 0
                when inha.gdgoc.domain.user.enums.UserRole.ORGANIZER then 1
                when inha.gdgoc.domain.user.enums.UserRole.LEAD then 2
                when inha.gdgoc.domain.user.enums.UserRole.CORE then 3
                else 4 end,
            r.name asc, r.id asc
        """)
    Page<SemesterRoster> search(
        @Param("semester") AdmissionSemester semester,
        @Param("q") String q,
        @Param("role") UserRole role,
        @Param("team") TeamType team,
        Pageable pageable);
}
