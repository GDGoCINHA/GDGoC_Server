package inha.gdgoc.domain.admin.recruit.form.controller;

import static inha.gdgoc.domain.recruit.form.controller.message.RecruitDocumentMessage.RECRUIT_FORM_SAVED;
import static inha.gdgoc.domain.recruit.form.controller.message.RecruitDocumentMessage.RECRUIT_GUIDE_SAVED;

import inha.gdgoc.domain.admin.recruit.form.dto.request.RecruitDocumentSaveRequest;
import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitGuidePayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitTeamFormPayload;
import inha.gdgoc.domain.recruit.form.dto.response.RecruitDocumentResponse;
import inha.gdgoc.domain.recruit.form.service.RecruitDocumentService;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.audit.AuditAction;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import inha.gdgoc.global.dto.response.ApiResponse;
import inha.gdgoc.global.security.AccessGuard.AccessCondition;
import inha.gdgoc.global.security.AccessGuard;
import inha.gdgoc.global.security.annotation.Authorize;
import inha.gdgoc.global.security.annotation.Condition;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 지원서 양식과 모집 안내 수정. 저장하면 바로 지원 화면에 반영되므로 모집 기간과 같은 LEAD 이상으로 잡는다. */
@RestController
@RequestMapping("/api/v1/admin/recruit")
@RequiredArgsConstructor
@Authorize(@Condition(atLeast = UserRole.LEAD))
public class RecruitDocumentAdminController {

    private final RecruitDocumentService recruitDocumentService;
    private final AccessGuard accessGuard;

    @AuditAction("지원서 질문 수정")
    @PutMapping("/{recruitType}/form")
    public ResponseEntity<ApiResponse<RecruitDocumentResponse<RecruitFormPayload>, Void>> saveForm(
        @AuthenticationPrincipal CustomUserDetails me,
        @PathVariable RecruitType recruitType,
        @Valid @RequestBody RecruitDocumentSaveRequest<RecruitFormPayload> request) {
        return ResponseEntity.ok(ApiResponse.ok(
            RECRUIT_FORM_SAVED,
            recruitDocumentService.saveForm(
                recruitType, request.revision(), request.content(), me.getUserId())));
    }

    /** 팀 질문은 그 팀의 LEAD 와 ORGANIZER 이상만 고친다. */
    @AuditAction("운영진 팀별 질문 수정")
    @PutMapping("/core/form/teams/{team}")
    public ResponseEntity<ApiResponse<RecruitDocumentResponse<RecruitTeamFormPayload>, Void>> saveCoreTeamForm(
        @AuthenticationPrincipal CustomUserDetails me,
        @PathVariable TeamType team,
        @Valid @RequestBody RecruitDocumentSaveRequest<RecruitTeamFormPayload> request) {
        accessGuard.require(
            me, AccessCondition.of(UserRole.LEAD, team), AccessCondition.atLeast(UserRole.ORGANIZER));
        return ResponseEntity.ok(ApiResponse.ok(
            RECRUIT_FORM_SAVED,
            recruitDocumentService.saveTeamForm(team, request.revision(), request.content(), me.getUserId())));
    }

    @AuditAction("모집 안내 수정")
    @PutMapping("/guide")
    public ResponseEntity<ApiResponse<RecruitDocumentResponse<RecruitGuidePayload>, Void>> saveGuide(
        @AuthenticationPrincipal CustomUserDetails me,
        @Valid @RequestBody RecruitDocumentSaveRequest<RecruitGuidePayload> request) {
        return ResponseEntity.ok(ApiResponse.ok(
            RECRUIT_GUIDE_SAVED,
            recruitDocumentService.saveGuide(request.revision(), request.content(), me.getUserId())));
    }
}
