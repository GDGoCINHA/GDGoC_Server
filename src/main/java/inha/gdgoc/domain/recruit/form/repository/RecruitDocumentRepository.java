package inha.gdgoc.domain.recruit.form.repository;

import inha.gdgoc.domain.recruit.form.entity.RecruitDocument;
import inha.gdgoc.domain.recruit.form.enums.RecruitDocumentKind;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecruitDocumentRepository extends JpaRepository<RecruitDocument, RecruitDocumentKind> {

    /** 두 사람이 동시에 저장하면 뒷사람이 앞사람의 판 번호를 보고 거절되도록 행을 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from RecruitDocument d where d.kind = :kind")
    Optional<RecruitDocument> findForUpdate(@Param("kind") RecruitDocumentKind kind);
}
