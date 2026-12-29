package inha.gdgoc.domain.admin.recruit.core.controller;

import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreRoundUpdateRequest;
import inha.gdgoc.domain.recruit.core.dto.RecruitCoreRoundInfo;
import inha.gdgoc.domain.recruit.core.service.RecruitCoreRoundService;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.audit.AuditAction;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import inha.gdgoc.global.dto.response.ApiResponse;
import inha.gdgoc.global.security.annotation.Authorize;
import inha.gdgoc.global.security.annotation.Condition;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 운영진 모집 회차와 차수 관리.
 *
 * <p>차수를 올리면 앞 차수 불합격자의 재지원이 열린다. 모집 기간과 같은 무게라 권한도 LEAD 이상으로 맞춘다.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/recruit/core/round")
@RequiredArgsConstructor
@Authorize(@Condition(atLeast = UserRole.LEAD))
public class RecruitCoreRoundAdminController {

    private static final String ROUND_RETRIEVED = "운영진 모집 회차를 조회했습니다.";
    private static final String ROUND_UPDATED = "운영진 모집 회차를 변경했습니다.";

    private final RecruitCoreRoundService roundService;

    @GetMapping
    public ResponseEntity<ApiResponse<RecruitCoreRoundInfo, Void>> getRound() {
        return ResponseEntity.ok(ApiResponse.ok(ROUND_RETRIEVED, roundService.getCurrent()));
    }

    @AuditAction("운영진 모집 차수 수정")
    @PutMapping
    public ResponseEntity<ApiResponse<RecruitCoreRoundInfo, Void>> updateRound(
        @AuthenticationPrincipal CustomUserDetails me,
        @Valid @RequestBody RecruitCoreRoundUpdateRequest request) {

        RecruitCoreRoundInfo before = roundService.getCurrent();
        RecruitCoreRoundInfo after =
            roundService.change(request.session(), request.round(), me.getUserId());
        log.warn("[recruit-core] 모집 회차 변경 - before={}, after={}, by={}", before, after, me.getUserId());

        return ResponseEntity.ok(ApiResponse.ok(ROUND_UPDATED, after));
    }
}
