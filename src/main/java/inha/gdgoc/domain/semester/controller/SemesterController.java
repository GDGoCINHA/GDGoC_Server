package inha.gdgoc.domain.semester.controller;

import inha.gdgoc.domain.semester.controller.message.SemesterMessage;
import inha.gdgoc.domain.semester.dto.response.CurrentSemesterResponse;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import inha.gdgoc.global.dto.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 지금 학기. 로그인 없이 본다. */
@RestController
@RequestMapping("/api/v1/semesters")
@RequiredArgsConstructor
public class SemesterController {

    private final CurrentSemesterService currentSemesterService;

    @GetMapping("/current")
    public ResponseEntity<ApiResponse<CurrentSemesterResponse, Void>> current() {
        return ResponseEntity.ok(ApiResponse.ok(
            SemesterMessage.CURRENT_SEMESTER_RETRIEVED,
            CurrentSemesterResponse.from(currentSemesterService.current())));
    }
}
