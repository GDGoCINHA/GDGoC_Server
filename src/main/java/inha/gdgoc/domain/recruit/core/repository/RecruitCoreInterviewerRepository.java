package inha.gdgoc.domain.recruit.core.repository;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreInterviewer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecruitCoreInterviewerRepository extends JpaRepository<RecruitCoreInterviewer, Long> {

    List<RecruitCoreInterviewer> findAllByApplicationIdOrderById(Long applicationId);
}
