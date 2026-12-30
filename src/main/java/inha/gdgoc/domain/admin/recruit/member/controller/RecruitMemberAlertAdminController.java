package inha.gdgoc.domain.admin.recruit.member.controller;

import static inha.gdgoc.domain.admin.recruit.member.controller.message.RecruitMemberAlertAdminMessage.ALERT_MAIL_ENQUEUED;
import static inha.gdgoc.domain.admin.recruit.member.controller.message.RecruitMemberAlertAdminMessage.ALERT_MAIL_FAILED_RETRIED;
import static inha.gdgoc.domain.admin.recruit.member.controller.message.RecruitMemberAlertAdminMessage.ALERT_MAIL_TEMPLATE_RETRIEVED;
import static inha.gdgoc.domain.admin.recruit.member.controller.message.RecruitMemberAlertAdminMessage.ALERT_OVERVIEW_RETRIEVED;
import static inha.gdgoc.domain.admin.recruit.member.controller.message.RecruitMemberAlertAdminMessage.ALERT_SETTING_UPDATED;
import static inha.gdgoc.domain.admin.recruit.member.controller.message.RecruitMemberAlertAdminMessage.ALERT_SUBSCRIBERS_DELETED;
import static inha.gdgoc.domain.admin.recruit.member.controller.message.RecruitMemberAlertAdminMessage.ALERT_SUBSCRIBERS_RETRIEVED;

import inha.gdgoc.domain.admin.recruit.member.dto.request.RecruitMemberAlertMailRetryRequest;
import inha.gdgoc.domain.admin.recruit.member.dto.request.RecruitMemberAlertMailSendRequest;
import inha.gdgoc.domain.admin.recruit.member.dto.request.RecruitMemberAlertSettingRequest;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertMailRetryResponse;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertMailSendResponse;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertMailTemplateResponse;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertOverviewResponse;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertSubscriberDeleteResponse;
import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertSubscriberResponse;
import inha.gdgoc.domain.admin.recruit.member.service.RecruitMemberAlertAdminService;
import inha.gdgoc.domain.admin.recruit.member.service.RecruitMemberAlertSubscriberService;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertMailService;
import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertMailTemplate;
import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertSettingService;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.global.audit.AuditAction;
import inha.gdgoc.global.dto.response.ApiResponse;
import inha.gdgoc.global.dto.response.PageMeta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/admin/recruit/member/alert")
public class RecruitMemberAlertAdminController {

    private static final String LEAD_OR_HR_RULE =
            "@accessGuard.check(authentication,"
                    + " T(inha.gdgoc.global.security.AccessGuard$AccessCondition).atLeast("
                    + "T(inha.gdgoc.domain.user.enums.UserRole).LEAD),"
                    + " T(inha.gdgoc.global.security.AccessGuard$AccessCondition).of("
                    + "T(inha.gdgoc.domain.user.enums.UserRole).CORE,"
                    + " T(inha.gdgoc.domain.user.enums.TeamType).HR))";

    private static final String CORE_OR_HIGHER_RULE =
            "@accessGuard.check(authentication,"
                    + " T(inha.gdgoc.global.security.AccessGuard$AccessCondition).atLeast("
                    + "T(inha.gdgoc.domain.user.enums.UserRole).CORE))";

    private static final int MAX_SUBSCRIBERS = 100;

    private final RecruitMemberAlertAdminService adminService;
    private final RecruitMemberAlertSubscriberService subscriberService;
    private final RecruitMemberAlertMailService mailService;
    private final RecruitMemberAlertSettingService settingService;

    @Operation(summary = "모집 알림 신청·발송 현황 조회", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize(CORE_OR_HIGHER_RULE)
    @GetMapping
    public ResponseEntity<ApiResponse<RecruitMemberAlertOverviewResponse, Void>> getOverview() {
        return ResponseEntity.ok(ApiResponse.ok(ALERT_OVERVIEW_RETRIEVED, adminService.getOverview()));
    }

    @Operation(summary = "모집 알림 신청 표시 여부 변경", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize(LEAD_OR_HR_RULE)
    @AuditAction("모집 알림 신청 표시 변경")
    @PutMapping("/settings/{alertType}")
    public ResponseEntity<ApiResponse<Void, Void>> updateSetting(
            @PathVariable RecruitMemberAlertType alertType,
            @Valid @RequestBody RecruitMemberAlertSettingRequest request
    ) {
        settingService.changeEnabled(alertType, request.enabled());
        return ResponseEntity.ok(ApiResponse.ok(ALERT_SETTING_UPDATED));
    }

    @Operation(summary = "모집 알림 메일 문구 조회", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize(CORE_OR_HIGHER_RULE)
    @GetMapping("/mails/template")
    public ResponseEntity<ApiResponse<RecruitMemberAlertMailTemplateResponse, Void>> getTemplate(
            @RequestParam AdmissionSemester semester,
            @RequestParam RecruitMemberAlertType alertType
    ) {
        RecruitMemberAlertMailTemplate template = mailService.template(semester, alertType);
        return ResponseEntity.ok(ApiResponse.ok(
                ALERT_MAIL_TEMPLATE_RETRIEVED,
                new RecruitMemberAlertMailTemplateResponse(template.subject(), template.body())));
    }

    @Operation(summary = "모집 알림 메일 발송", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize(LEAD_OR_HR_RULE)
    @AuditAction("모집 알림 발송")
    @PostMapping("/mails")
    public ResponseEntity<ApiResponse<RecruitMemberAlertMailSendResponse, Void>> send(
            @Valid @RequestBody RecruitMemberAlertMailSendRequest request
    ) {
        int enqueued = mailService.enqueue(
                request.semester(), request.alertType(), request.subject(), request.body());
        return ResponseEntity.ok(ApiResponse.ok(
                ALERT_MAIL_ENQUEUED, new RecruitMemberAlertMailSendResponse(enqueued)));
    }

    @Operation(summary = "실패한 모집 알림 메일 재시도", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize(LEAD_OR_HR_RULE)
    @AuditAction("모집 알림 재발송")
    @PostMapping("/mails/retry-failed")
    public ResponseEntity<ApiResponse<RecruitMemberAlertMailRetryResponse, Void>> retryFailed(
            @Valid @RequestBody RecruitMemberAlertMailRetryRequest request
    ) {
        int retried = mailService.retryFailed(request.semester(), request.alertType());
        return ResponseEntity.ok(ApiResponse.ok(
                ALERT_MAIL_FAILED_RETRIED, new RecruitMemberAlertMailRetryResponse(retried)));
    }

    @Operation(summary = "모집 알림 신청자 조회", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize(LEAD_OR_HR_RULE)
    @GetMapping("/subscribers")
    public ResponseEntity<ApiResponse<List<RecruitMemberAlertSubscriberResponse>, PageMeta>> getSubscribers(
            @RequestParam AdmissionSemester semester,
            @RequestParam RecruitMemberAlertType alertType,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_SUBSCRIBERS) int size
    ) {
        Page<RecruitMemberAlertSubscriberResponse> subscribers =
                subscriberService.search(semester, alertType, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.ok(
                ALERT_SUBSCRIBERS_RETRIEVED, subscribers.getContent(), PageMeta.of(subscribers)));
    }

    @Operation(summary = "고른 모집 알림 신청자 삭제", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize(LEAD_OR_HR_RULE)
    @AuditAction("모집 알림 신청자 삭제")
    @DeleteMapping("/subscribers")
    public ResponseEntity<ApiResponse<RecruitMemberAlertSubscriberDeleteResponse, Void>> deleteSubscribers(
            @RequestParam @Size(min = 1, max = MAX_SUBSCRIBERS) List<Long> ids
    ) {
        return deleted(subscriberService.deleteByIds(ids));
    }

    @Operation(summary = "학기·종류별 모집 알림 신청자 전체 삭제", security = {@SecurityRequirement(name = "BearerAuth")})
    @PreAuthorize(LEAD_OR_HR_RULE)
    @AuditAction("모집 알림 신청자 전체 삭제")
    @DeleteMapping("/subscribers/all")
    public ResponseEntity<ApiResponse<RecruitMemberAlertSubscriberDeleteResponse, Void>> deleteAllSubscribers(
            @RequestParam AdmissionSemester semester,
            @RequestParam RecruitMemberAlertType alertType
    ) {
        return deleted(subscriberService.deleteAll(semester, alertType));
    }

    private static ResponseEntity<ApiResponse<RecruitMemberAlertSubscriberDeleteResponse, Void>> deleted(int count) {
        return ResponseEntity.ok(ApiResponse.ok(
                ALERT_SUBSCRIBERS_DELETED, new RecruitMemberAlertSubscriberDeleteResponse(count)));
    }
}
