package inha.gdgoc.domain.recruit.core.repository;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreReviewNote;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecruitCoreReviewNoteRepository extends JpaRepository<RecruitCoreReviewNote, Long> {

    List<RecruitCoreReviewNote> findAllByApplicationIdOrderById(Long applicationId);

    Optional<RecruitCoreReviewNote> findByIdAndApplicationId(Long id, Long applicationId);
}
