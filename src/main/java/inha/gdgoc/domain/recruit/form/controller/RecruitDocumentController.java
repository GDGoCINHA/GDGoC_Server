package inha.gdgoc.domain.recruit.form.controller;

import static inha.gdgoc.domain.recruit.form.controller.message.RecruitDocumentMessage.RECRUIT_FORM_RETRIEVED;
import static inha.gdgoc.domain.recruit.form.controller.message.RecruitDocumentMessage.RECRUIT_GUIDE_RETRIEVED;

import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitGuidePayload;
import inha.gdgoc.domain.recruit.form.dto.response.RecruitDocumentResponse;
import inha.gdgoc.domain.recruit.form.dto.response.RecruitTeamFormResponse;
import inha.gdgoc.domain.recruit.form.service.RecruitDocumentService;
import inha.gdgoc.global.dto.response.ApiResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 지원 화면과 랜딩이 읽는 양식과 안내. 로그인 전에도 보이므로 SecurityConfig 의 permitAll 에 경로마다 적는다. */
@RestController
@RequestMapping("/api/v1/recruit")
@RequiredArgsConstructor
public class RecruitDocumentController {

    private final RecruitDocumentService recruitDocumentService;

    @GetMapping("/core/form")
    public ResponseEntity<ApiResponse<RecruitDocumentResponse<RecruitFormPayload>, Void>> getCoreForm() {
        return ResponseEntity.ok(
            ApiResponse.ok(RECRUIT_FORM_RETRIEVED, recruitDocumentService.getForm(RecruitType.CORE)));
    }

    /** 지원자가 팀을 고르는 순간 질문이 보이도록 모든 팀의 질문을 한 번에 준다. */
    @GetMapping("/core/form/teams")
    public ResponseEntity<ApiResponse<List<RecruitTeamFormResponse>, Void>> getCoreTeamForms() {
        return ResponseEntity.ok(ApiResponse.ok(RECRUIT_FORM_RETRIEVED, recruitDocumentService.getTeamForms()));
    }

    @GetMapping("/member/form")
    public ResponseEntity<ApiResponse<RecruitDocumentResponse<RecruitFormPayload>, Void>> getMemberForm() {
        return ResponseEntity.ok(
            ApiResponse.ok(RECRUIT_FORM_RETRIEVED, recruitDocumentService.getForm(RecruitType.MEMBER)));
    }

    @GetMapping("/guide")
    public ResponseEntity<ApiResponse<RecruitDocumentResponse<RecruitGuidePayload>, Void>> getGuide() {
        return ResponseEntity.ok(ApiResponse.ok(RECRUIT_GUIDE_RETRIEVED, recruitDocumentService.getGuide()));
    }
}
