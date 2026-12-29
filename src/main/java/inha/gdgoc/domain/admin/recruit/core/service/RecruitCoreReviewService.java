package inha.gdgoc.domain.admin.recruit.core.service;

import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreInterviewStartRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreInterviewUpdateRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreReviewNoteCreateRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreReviewNoteUpdateRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreVoteRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreInterviewerCandidateResponse;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse.Decision;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse.Interview;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse.Interviewer;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse.Note;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse.Permissions;
import inha.gdgoc.domain.admin.recruit.core.exception.RecruitCoreReviewErrorCode;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreInterviewer;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreReviewNote;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreReviewNoteKind;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreInterviewerRepository;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreReviewNoteRepository;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.DevRole;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.exception.GlobalErrorCode;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영진 지원서의 서류 의논과 면접.
 *
 * <p>서류 → 면접 → 최종 결정 순서다. 최종 합격·불합격은 {@link RecruitCoreAdminService} 가 처리한다. 바꾸는
 * 요청은 모두 바뀐 심사 상황을 돌려준다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class RecruitCoreReviewService {

    private static final List<UserRole> INTERVIEWER_ROLES =
        Arrays.stream(UserRole.values()).filter(role -> UserRole.hasAtLeast(role, UserRole.LEAD)).toList();

    private final RecruitCoreReviewAccess access;
    private final RecruitCoreInterviewerRepository interviewerRepository;
    private final RecruitCoreReviewNoteRepository noteRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public RecruitCoreReviewResponse getReview(Long applicationId, Long me) {
        return toResponse(access.forRead(applicationId, me), me);
    }

    @Transactional(readOnly = true)
    public List<RecruitCoreInterviewerCandidateResponse> getCandidates(Long applicationId, Long me) {
        RecruitCoreApplication application = access.forRead(applicationId, me);
        return userRepository.findByUserRoleInOrDevRole(INTERVIEWER_ROLES, DevRole.ADMIN).stream()
            .filter(user -> !application.isOwnedBy(user.getId()))
            .sorted(Comparator.comparing(User::getName))
            .map(RecruitCoreInterviewerCandidateResponse::from)
            .toList();
    }

    public RecruitCoreReviewResponse startInterview(
        Long applicationId, Long me, RecruitCoreInterviewStartRequest request) {
        RecruitCoreApplication application = access.forUpdate(applicationId, me);
        if (application.getResultStatus() == RecruitCoreResultStatus.INTERVIEW) {
            throw new BusinessException(RecruitCoreReviewErrorCode.ALREADY_INTERVIEWING);
        }
        application.passDocument(me, request.note().trim(), Instant.now());
        return toResponse(application, me);
    }

    public RecruitCoreReviewResponse updateInterview(
        Long applicationId, Long me, RecruitCoreInterviewUpdateRequest request) {
        RecruitCoreApplication application = access.forInterviewUpdate(applicationId, me);
        application.scheduleInterview(
            request.interviewAt(), trimToNull(request.location()), trimToNull(request.notice()));
        replaceInterviewers(application, request.interviewerIds());
        return toResponse(application, me);
    }

    public RecruitCoreReviewResponse vote(Long applicationId, Long me, RecruitCoreVoteRequest request) {
        RecruitCoreApplication application = access.forInterviewUpdate(applicationId, me);
        RecruitCoreInterviewPanel panel = panelOf(applicationId);
        RecruitCoreInterviewer interviewer = panel.find(me).orElseGet(() -> {
            if (!panel.needsSubstitute()) {
                throw new BusinessException(RecruitCoreReviewErrorCode.NOT_INTERVIEWER);
            }
            return interviewerRepository.save(
                RecruitCoreInterviewer.of(applicationId, me, getUser(me).getName(), true));
        });
        interviewer.vote(request.vote(), request.comment().trim(), Instant.now());
        return toResponse(application, me);
    }

    /** 투표를 거둔다. 빈자리를 채운 사람은 자리도 함께 비워 다른 사람이 채울 수 있게 한다. */
    public RecruitCoreReviewResponse cancelVote(Long applicationId, Long me) {
        RecruitCoreApplication application = access.forInterviewUpdate(applicationId, me);
        RecruitCoreInterviewer interviewer = panelOf(applicationId).find(me)
            .orElseThrow(() -> new BusinessException(RecruitCoreReviewErrorCode.NOT_INTERVIEWER));
        if (interviewer.isSubstitute()) {
            interviewerRepository.delete(interviewer);
        } else {
            interviewer.cancelVote();
        }
        return toResponse(application, me);
    }

    public RecruitCoreReviewResponse addNote(
        Long applicationId, Long me, RecruitCoreReviewNoteCreateRequest request) {
        RecruitCoreApplication application = request.kind() == RecruitCoreReviewNoteKind.DOCUMENT_COMMENT
            ? access.forUpdate(applicationId, me)
            : access.forInterviewUpdate(applicationId, me);
        noteRepository.save(RecruitCoreReviewNote.of(
            applicationId, request.kind(), questionFor(request.kind(), request.question()),
            request.content().trim(), me, getUser(me).getName()));
        return toResponse(application, me);
    }

    public RecruitCoreReviewResponse updateNote(
        Long applicationId, Long noteId, Long me, RecruitCoreReviewNoteUpdateRequest request) {
        RecruitCoreApplication application = access.forUpdate(applicationId, me);
        RecruitCoreReviewNote note = getOwnNote(applicationId, noteId, me);
        note.change(questionFor(note.getKind(), request.question()), request.content().trim());
        noteRepository.flush();
        return toResponse(application, me);
    }

    public RecruitCoreReviewResponse deleteNote(Long applicationId, Long noteId, Long me) {
        RecruitCoreApplication application = access.forUpdate(applicationId, me);
        noteRepository.delete(getOwnNote(applicationId, noteId, me));
        return toResponse(application, me);
    }

    private void replaceInterviewers(RecruitCoreApplication application, Set<Long> userIds) {
        List<RecruitCoreInterviewer> current = panelOf(application.getId()).members();
        // 계정이 지워진 면접관은 화면에서 다시 고를 수 없다. 투표했다면 그 자리를 그대로 둔다.
        List<RecruitCoreInterviewer> removed = current.stream()
            .filter(member -> member.getUserId() == null ? !member.hasVoted() : !userIds.contains(member.getUserId()))
            .toList();
        if (removed.stream().anyMatch(RecruitCoreInterviewer::hasVoted)) {
            throw new BusinessException(RecruitCoreReviewErrorCode.INTERVIEWER_VOTED);
        }
        interviewerRepository.deleteAll(removed);

        List<Long> added = userIds.stream()
            .filter(userId -> current.stream().noneMatch(member -> member.isUser(userId)))
            .toList();
        if (current.size() - removed.size() + added.size() > RecruitCoreInterviewPanel.MAX_INTERVIEWERS) {
            throw new BusinessException(RecruitCoreReviewErrorCode.TOO_MANY_INTERVIEWERS);
        }
        List<User> users = userRepository.findAllById(added);
        boolean allowed = users.size() == added.size() && users.stream().allMatch(user ->
            INTERVIEWER_ROLES.contains(user.getAuthority()) && !application.isOwnedBy(user.getId()));
        if (!allowed) {
            throw new BusinessException(RecruitCoreReviewErrorCode.INVALID_INTERVIEWER);
        }
        interviewerRepository.saveAll(users.stream()
            .map(user -> RecruitCoreInterviewer.of(application.getId(), user.getId(), user.getName(), false))
            .toList());
    }

    private RecruitCoreInterviewPanel panelOf(Long applicationId) {
        return new RecruitCoreInterviewPanel(interviewerRepository.findAllByApplicationIdOrderById(applicationId));
    }

    private RecruitCoreReviewNote getOwnNote(Long applicationId, Long noteId, Long me) {
        RecruitCoreReviewNote note = noteRepository.findByIdAndApplicationId(noteId, applicationId)
            .orElseThrow(() -> new BusinessException(GlobalErrorCode.RESOURCE_NOT_FOUND));
        if (!note.isWrittenBy(me)) {
            throw new BusinessException(RecruitCoreReviewErrorCode.NOT_AUTHOR);
        }
        return note;
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new BusinessException(GlobalErrorCode.RESOURCE_NOT_FOUND));
    }

    private static String questionFor(RecruitCoreReviewNoteKind kind, String question) {
        String trimmed = trimToNull(question);
        if ((kind == RecruitCoreReviewNoteKind.INTERVIEW_QNA) != (trimmed != null)) {
            throw new BusinessException(RecruitCoreReviewErrorCode.INVALID_QUESTION);
        }
        return trimmed;
    }

    private static String trimToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    private RecruitCoreReviewResponse toResponse(RecruitCoreApplication application, Long me) {
        RecruitCoreInterviewPanel panel = panelOf(application.getId());
        boolean editable = access.isEditable(application);
        boolean interviewing = application.getResultStatus() == RecruitCoreResultStatus.INTERVIEW;

        return new RecruitCoreReviewResponse(
            application.getResultStatus(),
            decision(application.getDocumentPassedAt(), application.getDocumentPassedBy(),
                application.getDocumentNote()),
            decision(application.getReviewedAt(), application.getReviewedBy(), application.getResultNote()),
            new Interview(
                application.getInterviewAt(), application.getInterviewLocation(), application.getInterviewNotice()),
            panel.members().stream().map(Interviewer::from).toList(),
            panel.approvals(),
            RecruitCoreInterviewPanel.REQUIRED_APPROVALS,
            RecruitCoreInterviewPanel.MAX_INTERVIEWERS,
            noteRepository.findAllByApplicationIdOrderById(application.getId()).stream()
                .map(note -> Note.from(note, me))
                .toList(),
            new Permissions(
                editable,
                editable && !interviewing,
                editable && interviewing && panel.canVote(me),
                editable && interviewing && panel.isApproved(),
                editable && !panel.isApproved()));
    }

    private Decision decision(Instant at, Long by, String note) {
        if (at == null) {
            return null;
        }
        String name = by == null ? null : userRepository.findById(by).map(User::getName).orElse(null);
        return new Decision(at, name, note);
    }
}
