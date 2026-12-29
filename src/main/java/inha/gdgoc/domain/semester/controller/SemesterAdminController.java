package inha.gdgoc.domain.semester.controller;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.controller.message.SemesterMessage;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest;
import inha.gdgoc.domain.semester.dto.response.SemesterResponse;
import inha.gdgoc.domain.semester.dto.response.SemesterRosterResponse;
import inha.gdgoc.domain.semester.dto.response.SemesterTransitionPreviewResponse;
import inha.gdgoc.domain.semester.dto.response.SemesterTransitionResponse;
import inha.gdgoc.domain.semester.service.SemesterQueryService;
import inha.gdgoc.domain.semester.service.SemesterTransitionService;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.audit.AuditAction;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import inha.gdgoc.global.dto.response.ApiResponse;
import inha.gdgoc.global.dto.response.PageMeta;
import inha.gdgoc.global.security.AccessGuard;
import inha.gdgoc.global.security.AccessGuard.AccessCondition;
import inha.gdgoc.global.security.annotation.Authorize;
import inha.gdgoc.global.security.annotation.Condition;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 지난 학기 명단과 학기 전환.
 *
 * <p>명단은 CORE 이상이 보고, 연락처는 LEAD 이상과 HR팀에게만 준다. 전환은 부원 전체의 권한을 바꾸므로
 * ORGANIZER 이상만 실행한다.
 */
@RestController
@RequestMapping("/api/v1/admin/semesters")
@RequiredArgsConstructor
@Authorize(@Condition(atLeast = UserRole.CORE))
public class SemesterAdminController {

    private final SemesterQueryService semesterQueryService;
    private final SemesterTransitionService semesterTransitionService;
    private final AccessGuard accessGuard;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SemesterResponse>, Void>> list() {
        return ResponseEntity.ok(
            ApiResponse.ok(SemesterMessage.SEMESTER_LIST_RETRIEVED, semesterQueryService.findAll()));
    }

    @AuditAction("학기 명단 열람")
    @GetMapping("/{code}/roster")
    public ResponseEntity<ApiResponse<List<SemesterRosterResponse>, PageMeta>> roster(
        @AuthenticationPrincipal CustomUserDetails me,
        @PathVariable AdmissionSemester code,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) UserRole role,
        @RequestParam(required = false) TeamType team,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size) {
        boolean showContacts = accessGuard.check(
            me,
            AccessCondition.atLeast(UserRole.LEAD),
            AccessCondition.of(UserRole.CORE, TeamType.HR));
        Page<SemesterRosterResponse> result =
            semesterQueryService.findRoster(code, q, role, team, page, size, showContacts);
        return ResponseEntity.ok(ApiResponse.ok(
            SemesterMessage.SEMESTER_ROSTER_RETRIEVED, result.getContent(), PageMeta.of(result)));
    }

    @Authorize(@Condition(atLeast = UserRole.ORGANIZER))
    @AuditAction("학기 전환 미리보기 열람")
    @GetMapping("/transition/preview")
    public ResponseEntity<ApiResponse<SemesterTransitionPreviewResponse, Void>> preview() {
        return ResponseEntity.ok(
            ApiResponse.ok(SemesterMessage.TRANSITION_PREVIEWED, semesterTransitionService.preview()));
    }

    @Authorize(@Condition(atLeast = UserRole.ORGANIZER))
    @AuditAction("학기 전환")
    @PostMapping("/transition")
    public ResponseEntity<ApiResponse<SemesterTransitionResponse, Void>> transition(
        @AuthenticationPrincipal CustomUserDetails me,
        @Valid @RequestBody SemesterTransitionRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(
            SemesterMessage.TRANSITION_COMPLETED,
            semesterTransitionService.transition(request, me.getUserId())));
    }
}
