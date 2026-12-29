package inha.gdgoc.domain.admin.recruit.core.service;

import inha.gdgoc.domain.admin.recruit.core.exception.RecruitCoreReviewErrorCode;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.exception.SemesterErrorCode;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.exception.GlobalErrorCode;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 심사하려는 지원서를 꺼낸다. 역할 검사는 컨트롤러가 하고, 여기서는 지원서에 따라 달라지는 조건을 본다.
 *
 * <p>LEAD 이상이라도 본인의 지원서는 심사 화면에서 볼 수 없다. 본인에 대한 댓글과 투표가 실려 있다.
 */
@Component
@RequiredArgsConstructor
class RecruitCoreReviewAccess {

    private final RecruitCoreApplicationRepository repository;
    private final CurrentSemesterService currentSemesterService;

    RecruitCoreApplication forRead(Long applicationId, Long reviewerId) {
        return reviewable(repository.findById(applicationId), reviewerId);
    }

    /** 결과가 정해졌거나 학기가 닫힌 지원서는 바꿀 수 없다. 같은 지원서를 동시에 바꾸지 못하게 잠근다. */
    RecruitCoreApplication forUpdate(Long applicationId, Long reviewerId) {
        AdmissionSemester current = currentSemesterService.lockCurrent();
        RecruitCoreApplication application = reviewable(repository.findByIdForUpdate(applicationId), reviewerId);
        if (isClosed(application, current)) {
            throw new BusinessException(SemesterErrorCode.SEMESTER_CLOSED);
        }
        if (application.getResultStatus().isDecided()) {
            throw new BusinessException(RecruitCoreReviewErrorCode.ALREADY_DECIDED);
        }
        return application;
    }

    RecruitCoreApplication forInterviewUpdate(Long applicationId, Long reviewerId) {
        RecruitCoreApplication application = forUpdate(applicationId, reviewerId);
        if (application.getResultStatus() != RecruitCoreResultStatus.INTERVIEW) {
            throw new BusinessException(RecruitCoreReviewErrorCode.NOT_INTERVIEWING);
        }
        return application;
    }

    boolean isEditable(RecruitCoreApplication application) {
        return !application.getResultStatus().isDecided()
            && !isClosed(application, currentSemesterService.current());
    }

    private static RecruitCoreApplication reviewable(Optional<RecruitCoreApplication> found, Long reviewerId) {
        RecruitCoreApplication application =
            found.orElseThrow(() -> new BusinessException(GlobalErrorCode.RESOURCE_NOT_FOUND));
        if (application.isOwnedBy(reviewerId)) {
            throw new BusinessException(RecruitCoreReviewErrorCode.OWN_APPLICATION);
        }
        return application;
    }

    private static boolean isClosed(RecruitCoreApplication application, AdmissionSemester current) {
        return AdmissionSemester.fromLabel(application.getSession())
            .filter(semester -> semester.isBefore(current))
            .isPresent();
    }
}
