package inha.gdgoc.domain.admin.recruit.core.service;

import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreApplicationAcceptRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreApplicationRejectRequest;
import inha.gdgoc.domain.admin.recruit.core.exception.RecruitCoreReviewErrorCode;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreApplicantDetailResponse;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreApplicationDecisionResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCorePreviousApplicationResponse;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreInterviewerRepository;
import inha.gdgoc.domain.recruit.form.service.RecruitFileService;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.audit.AuditDetail;
import inha.gdgoc.global.exception.BusinessException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RecruitCoreAdminService {

    private final RecruitCoreApplicationRepository repository;
    private final RecruitFileService recruitFileService;
    private final RecruitCoreReviewAccess access;
    private final RecruitCoreInterviewerRepository interviewerRepository;

    @Transactional(readOnly = true)
    public Page<RecruitCoreApplication> searchApplications(
        String session,
        Integer round,
        RecruitCoreResultStatus status,
        TeamType team,
        Pageable pageable
    ) {
        Specification<RecruitCoreApplication> spec = Specification.where(bySession(session));
        if (round != null) {
            spec = spec.and((root, query, builder) -> builder.equal(root.get("round"), round));
        }
        if (status != null) {
            spec = spec.and((root, query, builder) -> builder.equal(root.get("resultStatus"), status));
        }
        if (team != null) {
            spec = spec.and((root, query, builder) -> builder.equal(root.get("team"), team.name()));
        }
        return repository.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public RecruitCoreApplicantDetailResponse getApplicationDetail(Long applicationId, Long reviewerId) {
        RecruitCoreApplication application = access.forRead(applicationId, reviewerId);
        return RecruitCoreApplicantDetailResponse.forReviewer(
            application,
            recruitFileService::describe,
            findPreviousApplications(application));
    }

    private List<RecruitCorePreviousApplicationResponse> findPreviousApplications(RecruitCoreApplication application) {
        return repository
            .findAllByUserIdAndSessionOrderByRoundDescIdDesc(application.getUser().getId(), application.getSession())
            .stream()
            .filter(other -> other.getRound() < application.getRound())
            .map(RecruitCorePreviousApplicationResponse::from)
            .toList();
    }

    /** 최종 합격. 동의가 모여도 저절로 합격하지 않고, LEAD 이상 한 명이 확정한다. */
    @Transactional
    public RecruitCoreApplicationDecisionResponse accept(
        Long applicationId,
        Long reviewerId,
        RecruitCoreApplicationAcceptRequest request
    ) {
        RecruitCoreApplication application = access.forInterviewUpdate(applicationId, reviewerId);
        if (!isApproved(applicationId)) {
            throw new BusinessException(RecruitCoreReviewErrorCode.NOT_ENOUGH_APPROVALS);
        }
        User applicant = application.getUser();
        if (applicant.isWithdrawn()) {
            throw new BusinessException(RecruitCoreReviewErrorCode.APPLICANT_WITHDRAWN);
        }
        Instant now = Instant.now();
        RecruitCoreResultStatus before = application.getResultStatus();
        application.accept(reviewerId, request.resultNote(), now);

        AuditDetail.change("결과", before, application.getResultStatus());
        application.recordApplicantBefore(applicant.getUserRole(), applicant.getTeam());
        if (!UserRole.hasAtLeast(applicant.getUserRole(), UserRole.CORE)) {
            AuditDetail.change("역할", applicant.getUserRole(), UserRole.CORE);
            applicant.changeRole(UserRole.CORE);
        }
        TeamType applicantTeam = applicant.getTeam();
        TeamType applicationTeam = TeamType.fromOrNull(application.getTeam());
        if (applicationTeam != null && (Boolean.TRUE.equals(request.overwriteTeamIfExists()) || applicantTeam == null)) {
            AuditDetail.change("팀", applicantTeam, applicationTeam);
            applicant.changeTeam(applicationTeam);
            applicantTeam = applicationTeam;
        }

        return RecruitCoreApplicationDecisionResponse.accepted(
            application,
            applicant.getUserRole(),
            applicantTeam
        );
    }

    /** 서류 불합격과 최종 불합격. 면접에 오지 않은 지원자도 있어 투표를 기다리지 않는다. */
    @Transactional
    public RecruitCoreApplicationDecisionResponse reject(
        Long applicationId,
        Long reviewerId,
        RecruitCoreApplicationRejectRequest request
    ) {
        RecruitCoreApplication application = access.forUpdate(applicationId, reviewerId);
        if (isApproved(applicationId)) {
            throw new BusinessException(RecruitCoreReviewErrorCode.ENOUGH_APPROVALS);
        }
        Instant now = Instant.now();
        RecruitCoreResultStatus before = application.getResultStatus();
        application.reject(reviewerId, request.resultNote(), now);
        AuditDetail.change("결과", before, application.getResultStatus());
        return RecruitCoreApplicationDecisionResponse.rejected(application);
    }

    private Specification<RecruitCoreApplication> bySession(String session) {
        return (root, query, builder) -> builder.equal(root.get("session"), Objects.requireNonNull(session));
    }

    private boolean isApproved(Long applicationId) {
        return new RecruitCoreInterviewPanel(interviewerRepository.findAllByApplicationIdOrderById(applicationId))
            .isApproved();
    }
}
