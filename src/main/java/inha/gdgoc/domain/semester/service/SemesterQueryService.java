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
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private final CurrentSemesterService currentSemesterService;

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

    /**
     * 지난 학기 명단에서 그 역할이었던 사람. 연락처는 담지 않는다. 끝나지 않은 학기면 비어 있다.
     *
     * <p>전환 체계가 생기기 전 학기는 자기 명단이 없으므로, 그 뒤 가장 가까운 명단을 쓴다.
     */
    public Optional<List<SemesterRosterResponse>> findPastRoster(
        AdmissionSemester semester, Collection<UserRole> roles) {
        if (!currentSemesterService.isClosed(semester)) {
            return Optional.empty();
        }
        return rosterRepository.findSemesters().stream()
            .filter(candidate -> !candidate.isBefore(semester))
            .min(Comparator.naturalOrder())
            .map(found -> rosterRepository.findAllBySemesterAndRoleIn(found, roles).stream()
                .map(row -> SemesterRosterResponse.from(row, false))
                .toList());
    }
}
