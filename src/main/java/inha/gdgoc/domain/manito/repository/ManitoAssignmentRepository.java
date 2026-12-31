package inha.gdgoc.domain.manito.repository;

import inha.gdgoc.domain.manito.entity.ManitoAssignment;
import inha.gdgoc.domain.manito.entity.ManitoSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ManitoAssignmentRepository extends JpaRepository<ManitoAssignment, Long> {

    /**
     * 특정 세션 + 학번(studentId)
     * - verify API에서 사용
     */
    Optional<ManitoAssignment> findBySessionAndStudentId(ManitoSession session, String studentId);

    /**
     * 특정 세션 전체 조회
     * - admin 화면 (일괄 조회)
     */
    List<ManitoAssignment> findBySession(ManitoSession session);
}