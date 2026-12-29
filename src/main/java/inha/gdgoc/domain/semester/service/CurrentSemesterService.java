package inha.gdgoc.domain.semester.service;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.enums.SemesterStatus;
import inha.gdgoc.domain.semester.exception.SemesterErrorCode;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.util.SemesterCalculator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 지금 학기를 알려 준다.
 *
 * <p>운영진이 전환한 학기를 쓴다. 날짜로 정하면 전환하지 않았는데도 2월에 학기가 넘어가고, 반대로 1월에 전환해도
 * 지난 학기 지원서로 승격된다. 등록된 학기가 하나도 없을 때만 날짜로 계산한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurrentSemesterService {

    private final SemesterRepository semesterRepository;
    private final SemesterCalculator semesterCalculator;

    public AdmissionSemester current() {
        return semesterRepository.findByStatus(SemesterStatus.ACTIVE)
            .map(Semester::getCode)
            .orElseGet(semesterCalculator::currentSemester);
    }

    /**
     * 지금 학기를 읽고, 이 트랜잭션이 끝날 때까지 전환을 막는다. 학기를 보고 역할을 바꾸는 자리에서 쓴다.
     *
     * <p>역할을 바꿀 사용자를 읽기 전에 불러야 한다. 먼저 읽으면 전환이 바꾼 값을 못 본다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public AdmissionSemester lockCurrent() {
        return semesterRepository.findByStatusForShare(SemesterStatus.ACTIVE)
            // 전환을 기다리다 깨어나면 기다리던 행은 이미 닫혀 있다. 새 학기 행은 다시 조회해야 보인다.
            .or(() -> semesterRepository.findByStatusForShare(SemesterStatus.ACTIVE))
            .map(Semester::getCode)
            .orElseGet(semesterCalculator::currentSemester);
    }

    /** 글처럼 학기를 따로 저장하지 않는 것의 학기를 시각으로 알아낼 때 쓴다. */
    public SemesterTimeline timeline() {
        return new SemesterTimeline(semesterRepository.findAllByOrderByCodeDesc(), current(), semesterCalculator);
    }

    public boolean isClosed(AdmissionSemester semester) {
        return semester.isBefore(current());
    }

    public void requireOpen(AdmissionSemester semester) {
        if (isClosed(semester)) {
            throw new BusinessException(SemesterErrorCode.SEMESTER_CLOSED);
        }
    }

    /** 지금 신청한 모집 알림이 기다리는 학기. 전환이 날짜보다 앞섰으면 지금 학기를 쓴다. */
    public AdmissionSemester upcomingRecruitment() {
        AdmissionSemester byDate = semesterCalculator.upcomingRecruitment();
        AdmissionSemester current = current();
        return byDate.isBefore(current) ? current : byDate;
    }
}
