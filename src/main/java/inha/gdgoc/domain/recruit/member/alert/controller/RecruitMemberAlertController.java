package inha.gdgoc.domain.recruit.member.alert.controller;

import inha.gdgoc.domain.recruit.member.alert.dto.request.RecruitMemberAlertRequest;
import inha.gdgoc.domain.recruit.member.alert.dto.response.RecruitMemberAlertAvailabilityResponse;
import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertService;
import inha.gdgoc.global.dto.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인 없이 쓰는 모집 알림 신청 창구. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/recruit/member/alert")
public class RecruitMemberAlertController {

    private static final String AVAILABILITY_RETRIEVED = "신청할 수 있는 모집 알림을 조회했습니다.";
    private static final String REQUESTED = "모집 알림 신청을 완료했습니다.";

    private final RecruitMemberAlertService alertService;

    @Operation(summary = "지금 신청할 수 있는 모집 알림 조회")
    @GetMapping
    public ResponseEntity<ApiResponse<RecruitMemberAlertAvailabilityResponse, Void>> getAvailability() {
        RecruitMemberAlertAvailabilityResponse response =
                new RecruitMemberAlertAvailabilityResponse(alertService.availableType().orElse(null));
        return ResponseEntity.ok(ApiResponse.ok(AVAILABILITY_RETRIEVED, response));
    }

    @Operation(summary = "모집 알림 신청")
    @PostMapping
    public ResponseEntity<ApiResponse<Void, Void>> request(@Valid @RequestBody RecruitMemberAlertRequest request) {
        alertService.request(request);
        return ResponseEntity.ok(ApiResponse.ok(REQUESTED));
    }
}
