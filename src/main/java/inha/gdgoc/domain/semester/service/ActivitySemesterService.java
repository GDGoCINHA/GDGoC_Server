package inha.gdgoc.domain.semester.service;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.semester.dto.response.ActivitySemesterResponse;
import inha.gdgoc.domain.semester.dto.response.CurrentSemesterResponse;
import inha.gdgoc.domain.semester.entity.SemesterRoster;
import inha.gdgoc.domain.semester.repository.SemesterRosterRepository;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 누가 어느 학기에 활동했는지 알려 준다.
 *
 * <p>명단이 있는 학기는 명단만 믿는다. 학기 전환을 도입하기 전 학기는 명단이 없어 회비를 낸 부원 지원서와 합격한
 * 운영진 지원서로 대신한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ActivitySemesterService {

    private final SemesterRosterRepository rosterRepository;
    private final RecruitMemberRepository recruitMemberRepository;
    private final RecruitCoreApplicationRepository coreApplicationRepository;
    private final CurrentSemesterService currentSemesterService;

    /** 본인의 활동 학기. 최신 학기가 먼저 온다. */
    public List<ActivitySemesterResponse> findAll(User user) {
        AdmissionSemester current = currentSemesterService.current();
        Set<AdmissionSemester> recorded = recordedSemesters();
        List<RecruitCoreApplication> accepted =
            coreApplicationRepository.findAllByUserIdAndResultStatus(user.getId(), RecruitCoreResultStatus.ACCEPTED);
        Map<AdmissionSemester, ActivitySemesterResponse> found = new EnumMap<>(AdmissionSemester.class);

        for (SemesterRoster row : findRoster(user)) {
            keepHigher(found, ActivitySemesterResponse.of(row.getSemester(), row.getRole(), row.getTeam()));
        }
        for (RecruitMember application
            : recruitMemberRepository.findAllByEmailIgnoreCaseAndIsPayedTrue(user.getEmail().trim())) {
            AdmissionSemester semester = application.getAdmissionSemester();
            if (semester.isBefore(current) && !recorded.contains(semester)) {
                keepHigher(found, ActivitySemesterResponse.of(semester, UserRole.MEMBER, null));
            }
        }
        for (RecruitCoreApplication application : accepted) {
            AdmissionSemester.fromLabel(application.getSession())
                .filter(semester -> semester.isBefore(current) && !recorded.contains(semester))
                .ifPresent(semester -> keepHigher(found, ActivitySemesterResponse.of(
                    semester, UserRole.CORE, TeamType.fromOrNull(application.getTeam()))));
        }
        ActivitySemesterResponse now = thisSemester(user, accepted, current);
        if (now.role() != UserRole.GUEST) {
            found.put(current, now);
        }

        return found.values().stream()
            .sorted(Comparator.comparing(ActivitySemesterResponse::code).reversed())
            .toList();
    }

    /** 직전 학기 명단에 있었지만 이번 학기에 아직 지원하지 않은 사람이면 이번 학기를 돌려준다. */
    public Optional<CurrentSemesterResponse> findReapplySemester(User user) {
        if (!user.isGuest()) {
            return Optional.empty();
        }
        AdmissionSemester current = currentSemesterService.current();
        boolean wasActive = findRoster(user).stream()
            .anyMatch(row -> row.getSemester().next().filter(next -> next == current).isPresent());
        return wasActive && !hasApplied(user, current)
            ? Optional.of(CurrentSemesterResponse.from(current))
            : Optional.empty();
    }

    /**
     * 지원자마다 그 지원 학기보다 앞서 활동한 학기. 최신 학기가 먼저 온다.
     *
     * @return 지원서 id 별 학기. 신규 지원자는 빈 목록이다
     */
    public Map<Long, List<CurrentSemesterResponse>> findPrevious(Collection<RecruitMember> applications) {
        if (applications.isEmpty()) {
            return Map.of();
        }
        Set<String> emails = applications.stream()
            .map(application -> PersonKeys.email(application.getEmail())).collect(Collectors.toSet());
        Set<String> studentIds = applications.stream()
            .map(application -> application.getStudentId().trim()).collect(Collectors.toSet());
        Set<AdmissionSemester> recorded = recordedSemesters();
        Map<String, Set<AdmissionSemester>> semestersByPerson = new HashMap<>();

        for (SemesterRoster row : rosterRepository.findAllByPeople(emails, studentIds)) {
            addSemester(semestersByPerson, row.getEmail(), row.getStudentId(), row.getName(), row.getSemester());
        }
        for (RecruitMember paid : recruitMemberRepository.findAllPaidByPeople(emails, studentIds)) {
            if (!recorded.contains(paid.getAdmissionSemester())) {
                addSemester(semestersByPerson,
                    paid.getEmail(), paid.getStudentId(), paid.getName(), paid.getAdmissionSemester());
            }
        }
        for (RecruitCoreApplication core : coreApplicationRepository.findAllByPeople(
            emails, studentIds, RecruitCoreResultStatus.ACCEPTED)) {
            AdmissionSemester.fromLabel(core.getSession())
                .filter(semester -> !recorded.contains(semester))
                .ifPresent(semester -> addSemester(semestersByPerson,
                    core.getEmail(), core.getStudentId(), core.getName(), semester));
        }

        return applications.stream().collect(Collectors.toMap(
            RecruitMember::getId, application -> previousOf(application, semestersByPerson)));
    }

    private static List<CurrentSemesterResponse> previousOf(
        RecruitMember application, Map<String, Set<AdmissionSemester>> semestersByPerson) {
        return Stream.of(
                PersonKeys.email(application.getEmail()),
                PersonKeys.student(application.getStudentId(), application.getName()))
            .flatMap(key -> semestersByPerson.getOrDefault(key, Set.of()).stream())
            .filter(semester -> semester.isBefore(application.getAdmissionSemester()))
            .distinct()
            .sorted(Comparator.reverseOrder())
            .map(CurrentSemesterResponse::from)
            .toList();
    }

    private static void addSemester(
        Map<String, Set<AdmissionSemester>> semestersByPerson,
        String email, String studentId, String name, AdmissionSemester semester) {
        for (String key : List.of(PersonKeys.email(email), PersonKeys.student(studentId, name))) {
            semestersByPerson.computeIfAbsent(key, k -> EnumSet.noneOf(AdmissionSemester.class)).add(semester);
        }
    }

    private Set<AdmissionSemester> recordedSemesters() {
        return Set.copyOf(rosterRepository.findSemesters());
    }

    private List<SemesterRoster> findRoster(User user) {
        return rosterRepository.findAllByAccount(user.getId(), PersonKeys.email(user.getEmail()));
    }

    private boolean hasApplied(User user, AdmissionSemester semester) {
        return recruitMemberRepository.existsByEmailIgnoreCaseAndAdmissionSemester(user.getEmail().trim(), semester)
            || recruitMemberRepository.findByStudentIdAndAdmissionSemester(user.getStudentId(), semester)
                .filter(application -> PersonKeys.student(application.getStudentId(), application.getName())
                    .equals(PersonKeys.student(user.getStudentId(), user.getName())))
                .isPresent();
    }

    /** 다음 학기 운영진에 미리 합격한 사람은 이미 CORE 다. 이번 학기 활동은 합격 전 역할로 보여 준다. */
    private static ActivitySemesterResponse thisSemester(
        User user, List<RecruitCoreApplication> accepted, AdmissionSemester current) {
        Optional<RecruitCoreApplication> acceptedForNext = accepted.stream()
            .filter(application -> application.getRoleBefore() != null)
            .filter(application -> AdmissionSemester.fromLabel(application.getSession())
                .filter(current::isBefore).isPresent())
            .findFirst();
        if (acceptedForNext.isPresent() && UserRole.hasAtLeast(user.getUserRole(), UserRole.CORE)) {
            RecruitCoreApplication application = acceptedForNext.get();
            return ActivitySemesterResponse.of(
                current, application.getRoleBefore(), application.getTeamBefore());
        }
        return ActivitySemesterResponse.of(current, user.getUserRole(), user.getTeam());
    }

    private static void keepHigher(
        Map<AdmissionSemester, ActivitySemesterResponse> found, ActivitySemesterResponse activity) {
        found.merge(activity.code(), activity,
            (kept, added) -> UserRole.hasAtLeast(kept.role(), added.role()) ? kept : added);
    }
}
