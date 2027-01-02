package inha.gdgoc.domain.recruit.core.controller;

import inha.gdgoc.domain.recruit.core.dto.request.RecruitCoreApplicationCreateRequest;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreApplicantDetailResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreApplicationCreateResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreEligibilityResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreMyApplicationResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCorePeriodResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCorePrefillResponse;
import inha.gdgoc.domain.recruit.core.service.RecruitCoreApplicationService;
import inha.gdgoc.domain.recruit.form.controller.RecruitFileResponses;
import inha.gdgoc.domain.recruit.form.service.RecruitFileService;
import inha.gdgoc.global.audit.AuditAction;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Recruit Core - Guest", description = "운영진 리크루팅 지원 API")
@RestController
@RequestMapping("/api/v1/recruit/core")
@RequiredArgsConstructor
public class RecruitCoreController {

    private final RecruitCoreApplicationService service;
    private final RecruitFileService recruitFileService;

    // 인증을 걸지 않는다. 모집 시작 전에도 200 이어야 웹이 로그인을 요구하지 않고
    // "아직 시작 전" 안내를 띄울 수 있다.
    @Operation(summary = "모집 기간 조회 (공개)")
    @GetMapping("/period")
    public ResponseEntity<RecruitCorePeriodResponse> period() {
        return ResponseEntity.ok(service.getPeriod());
    }

    @Operation(summary = "지원 가능 여부 확인", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/eligibility")
    public ResponseEntity<RecruitCoreEligibilityResponse> eligibility(
        @AuthenticationPrincipal CustomUserDetails me
    ) {
        RecruitCoreEligibilityResponse response = service.checkEligibility(me.getUserId());
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "지원서 기본 정보 자동 채움", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/prefill")
    public ResponseEntity<RecruitCorePrefillResponse> prefill(
        @AuthenticationPrincipal CustomUserDetails me
    ) {
        RecruitCorePrefillResponse response = service.prefill(me.getUserId());
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "운영진 지원서 제출", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/applications")
    public ResponseEntity<RecruitCoreApplicationCreateResponse> submit(
        @AuthenticationPrincipal CustomUserDetails me,
        @Valid @RequestBody RecruitCoreApplicationCreateRequest request
    ) {
        RecruitCoreApplicationCreateResponse response = service.submit(me.getUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "나의 지원서 조회", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/applications/me")
    public ResponseEntity<RecruitCoreMyApplicationResponse> myApplication(
        @AuthenticationPrincipal CustomUserDetails me
    ) {
        RecruitCoreMyApplicationResponse response = service.getMyApplication(me.getUserId());
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "이번 회차에 낸 모든 차수의 지원서 조회", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/applications/me/all")
    public ResponseEntity<List<RecruitCoreMyApplicationResponse>> myApplications(
        @AuthenticationPrincipal CustomUserDetails me
    ) {
        return ResponseEntity.ok(service.getMyApplications(me.getUserId()));
    }

    @Operation(
        summary = "지원서 상세 조회 (본인/운영진)",
        security = {@SecurityRequirement(name = "BearerAuth")}
    )
    @PreAuthorize("isAuthenticated()")
    @AuditAction("운영진 지원서 열람")
    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<RecruitCoreApplicantDetailResponse> getApplication(
        @AuthenticationPrincipal CustomUserDetails me,
        @PathVariable Long applicationId
    ) {
        RecruitCoreApplicantDetailResponse response =
            service.getApplicantDetailForViewer(applicationId, me.getUserId(), me.getRole());
        return ResponseEntity.ok(response);
    }

    @Operation(
        summary = "지원서 첨부 파일 (본인/운영진)",
        security = {@SecurityRequirement(name = "BearerAuth")}
    )
    @PreAuthorize("isAuthenticated()")
    @AuditAction("운영진 지원서 첨부 파일 열람")
    @GetMapping("/applications/{applicationId}/files/{fileId}")
    public ResponseEntity<Resource> getApplicationFile(
        @AuthenticationPrincipal CustomUserDetails me,
        @PathVariable Long applicationId,
        @PathVariable String fileId
    ) {
        List<String> files = service.getStoredFilesForViewer(applicationId, me.getUserId(), me.getRole());
        return RecruitFileResponses.original(recruitFileService.open(files, fileId));
    }

    /** 열람 기록은 남기지 않는다. 작은 그림만 나가고, 지원서를 연 기록이 이미 남는다. */
    @Operation(
        summary = "지원서 첨부 이미지의 작은 그림 (본인/운영진)",
        security = {@SecurityRequirement(name = "BearerAuth")}
    )
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/applications/{applicationId}/files/{fileId}/thumbnail")
    public ResponseEntity<byte[]> getApplicationFileThumbnail(
        @AuthenticationPrincipal CustomUserDetails me,
        @PathVariable Long applicationId,
        @PathVariable String fileId
    ) {
        List<String> files = service.getStoredFilesForViewer(applicationId, me.getUserId(), me.getRole());
        return RecruitFileResponses.thumbnail(recruitFileService.thumbnail(files, fileId));
    }
}
