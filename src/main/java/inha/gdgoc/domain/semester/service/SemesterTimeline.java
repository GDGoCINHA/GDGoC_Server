package inha.gdgoc.domain.semester.service;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.global.util.SemesterCalculator;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/**
 * 어느 시각이 어느 학기였는지 알려 준다. 등록된 학기의 시작 시각으로 정하고, 그보다 앞선 시각만 날짜로 계산한다.
 *
 * <p>한 번 읽어 여러 글에 쓴다. 글마다 학기를 조회하지 않기 위해서다.
 */
public class SemesterTimeline {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    /** 최신순 */
    private final List<Semester> semesters;
    private final AdmissionSemester current;
    private final SemesterCalculator calculator;

    SemesterTimeline(List<Semester> semesters, AdmissionSemester current, SemesterCalculator calculator) {
        this.semesters = semesters;
        this.current = current;
        this.calculator = calculator;
    }

    public AdmissionSemester at(Instant time) {
        return semesters.stream()
            .filter(semester -> !semester.getStartedAt().isAfter(time))
            .map(Semester::getCode)
            .findFirst()
            .orElseGet(() -> calculator.of(time.atZone(ZONE).toLocalDate()));
    }

    public boolean isPast(AdmissionSemester semester) {
        return semester.isBefore(current);
    }
}
