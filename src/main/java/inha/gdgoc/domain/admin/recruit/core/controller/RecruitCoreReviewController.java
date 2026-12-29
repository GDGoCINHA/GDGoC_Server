package inha.gdgoc.domain.admin.recruit.core.controller;

import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreInterviewStartRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreInterviewUpdateRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreReviewNoteCreateRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreReviewNoteUpdateRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreVoteRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreInterviewerCandidateResponse;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse;
import inha.gdgoc.domain.admin.recruit.core.service.RecruitCoreReviewService;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.audit.AuditAction;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import inha.gdgoc.global.dto.response.ApiResponse;
import inha.gdgoc.global.security.annotation.Authorize;
import inha.gdgoc.global.security.annotation.Condition;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 운영진 지원서의 서류 의논과 면접. 지원서 열람과 같은 LEAD 이상으로 막는다. HR 팀 예외도 두지 않는다. */
@RestController
@RequestMapping("/api/v1/admin/recruit/core/applications/{applicationId}")
@RequiredArgsConstructor
@Authorize(@Condition(atLeast = UserRole.LEAD))
public class RecruitCoreReviewController {

    private static final String REVIEW_RETRIEVED = "심사 상황을 조회했습니다.";
    private static final String REVIEW_SAVED = "심사 내용을 저장했습니다.";

    private final RecruitCoreReviewService reviewService;

    @AuditAction("운영진 지원 심사 열람")
    @GetMapping("/review")
    public ResponseEntity<ApiResponse<RecruitCoreReviewResponse, Void>> getReview(
        @AuthenticationPrincipal CustomUserDetails me, @PathVariable Long applicationId) {
        return ResponseEntity.ok(
            ApiResponse.ok(REVIEW_RETRIEVED, reviewService.getReview(applicationId, me.getUserId())));
    }

    @GetMapping("/interviewer-candidates")
    public ResponseEntity<ApiResponse<List<RecruitCoreInterviewerCandidateResponse>, Void>> getCandidates(
        @AuthenticationPrincipal CustomUserDetails me, @PathVariable Long applicationId) {
        return ResponseEntity.ok(
            ApiResponse.ok(REVIEW_RETRIEVED, reviewService.getCandidates(applicationId, me.getUserId())));
    }

    /** 서류를 통과시키고 면접으로 넘긴다. */
    @AuditAction("운영진 면접 등록")
    @PostMapping("/interview")
    public ResponseEntity<ApiResponse<RecruitCoreReviewResponse, Void>> startInterview(
        @AuthenticationPrincipal CustomUserDetails me, @PathVariable Long applicationId,
        @Valid @RequestBody RecruitCoreInterviewStartRequest request) {
        return saved(reviewService.startInterview(applicationId, me.getUserId(), request));
    }

    @AuditAction("운영진 면접 수정")
    @PutMapping("/interview")
    public ResponseEntity<ApiResponse<RecruitCoreReviewResponse, Void>> updateInterview(
        @AuthenticationPrincipal CustomUserDetails me, @PathVariable Long applicationId,
        @Valid @RequestBody RecruitCoreInterviewUpdateRequest request) {
        return saved(reviewService.updateInterview(applicationId, me.getUserId(), request));
    }

    @AuditAction("운영진 지원 투표")
    @PutMapping("/vote")
    public ResponseEntity<ApiResponse<RecruitCoreReviewResponse, Void>> vote(
        @AuthenticationPrincipal CustomUserDetails me, @PathVariable Long applicationId,
        @Valid @RequestBody RecruitCoreVoteRequest request) {
        return saved(reviewService.vote(applicationId, me.getUserId(), request));
    }

    @AuditAction("운영진 지원 투표 취소")
    @DeleteMapping("/vote")
    public ResponseEntity<ApiResponse<RecruitCoreReviewResponse, Void>> cancelVote(
        @AuthenticationPrincipal CustomUserDetails me, @PathVariable Long applicationId) {
        return saved(reviewService.cancelVote(applicationId, me.getUserId()));
    }

    @AuditAction("운영진 지원 메모 등록")
    @PostMapping("/notes")
    public ResponseEntity<ApiResponse<RecruitCoreReviewResponse, Void>> addNote(
        @AuthenticationPrincipal CustomUserDetails me, @PathVariable Long applicationId,
        @Valid @RequestBody RecruitCoreReviewNoteCreateRequest request) {
        return saved(reviewService.addNote(applicationId, me.getUserId(), request));
    }

    @AuditAction("운영진 지원 메모 수정")
    @PutMapping("/notes/{noteId}")
    public ResponseEntity<ApiResponse<RecruitCoreReviewResponse, Void>> updateNote(
        @AuthenticationPrincipal CustomUserDetails me, @PathVariable Long applicationId, @PathVariable Long noteId,
        @Valid @RequestBody RecruitCoreReviewNoteUpdateRequest request) {
        return saved(reviewService.updateNote(applicationId, noteId, me.getUserId(), request));
    }

    @AuditAction("운영진 지원 메모 삭제")
    @DeleteMapping("/notes/{noteId}")
    public ResponseEntity<ApiResponse<RecruitCoreReviewResponse, Void>> deleteNote(
        @AuthenticationPrincipal CustomUserDetails me, @PathVariable Long applicationId, @PathVariable Long noteId) {
        return saved(reviewService.deleteNote(applicationId, noteId, me.getUserId()));
    }

    private static ResponseEntity<ApiResponse<RecruitCoreReviewResponse, Void>> saved(
        RecruitCoreReviewResponse response) {
        return ResponseEntity.ok(ApiResponse.ok(REVIEW_SAVED, response));
    }
}
