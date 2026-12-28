package inha.gdgoc.domain.semester.service;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.dto.response.SemesterResponse;
import inha.gdgoc.domain.semester.dto.response.SemesterRosterResponse;
import inha.gdgoc.domain.semester.exception.SemesterErrorCode;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.semester.repository.SemesterRosterRepository;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.exception.BusinessException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 학기 목록과 보존한 명단 조회. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SemesterQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final SemesterRepository semesterRepository;
    private final SemesterRosterRepository rosterRepository;

    public List<SemesterResponse> findAll() {
        Map<AdmissionSemester, Long> counts = rosterRepository.countBySemester().stream()
            .collect(Collectors.toMap(row -> (AdmissionSemester) row[0], row -> (Long) row[1]));
        return semesterRepository.findAllByOrderByCodeDesc().stream()
            .map(semester -> SemesterResponse.of(semester, counts.getOrDefault(semester.getCode(), 0L)))
            .toList();
    }

    public Page<SemesterRosterResponse> findRoster(
        AdmissionSemester semester,
        String q,
        UserRole role,
        TeamType team,
        int page,
        int size,
        boolean showContacts) {
        if (!semesterRepository.existsById(semester)) {
            throw new BusinessException(SemesterErrorCode.SEMESTER_NOT_FOUND);
        }
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return rosterRepository.search(semester, q == null ? "" : q.trim(), role, team, pageable)
            .map(row -> SemesterRosterResponse.from(row, showContacts));
    }
}
