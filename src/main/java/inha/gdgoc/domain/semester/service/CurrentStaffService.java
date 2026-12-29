package inha.gdgoc.domain.semester.service;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이번 학기 운영진이 누구인지 알려 준다. 지금 역할로 정하므로 언제 어떻게 운영진이 되었는지와 상관없다.
 *
 * <p>ADMIN 은 시스템 관리 계정이라 뺀다. 다음 학기 운영진에 미리 합격해 CORE 가 된 부원도 뺀다 — 이번 학기에는
 * 아직 운영진이 아니다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurrentStaffService {

    private static final Set<UserRole> STAFF_ROLES = Set.of(UserRole.CORE, UserRole.LEAD, UserRole.ORGANIZER);

    /** @param autoAssigned 이번 학기 운영진 지원에 합격하지 않고 지정되었거나 이어서 하는 사람인지 */
    public record CurrentStaff(User user, boolean autoAssigned) {
    }

    private final UserRepository userRepository;
    private final RecruitCoreApplicationRepository coreApplicationRepository;
    private final RecruitMemberRepository recruitMemberRepository;
    private final CurrentSemesterService currentSemesterService;

    /** 이번 학기 부원 지원서가 없는 운영진. 이름순이다. */
    public List<CurrentStaff> findAllWithoutMemberApplication() {
        AdmissionSemester current = currentSemesterService.current();
        Map<Long, List<RecruitCoreApplication>> accepted = Stream.concat(Stream.of(current), current.next().stream())
            .flatMap(semester -> coreApplicationRepository
                .findAllWithUser(semester.label(), RecruitCoreResultStatus.ACCEPTED).stream())
            .collect(Collectors.groupingBy(application -> application.getUser().getId()));
        List<User> staff = userRepository.findByUserRoleIn(STAFF_ROLES).stream()
            .filter(user -> isStaff(user, accepted.getOrDefault(user.getId(), List.of()), current))
            .toList();
        Set<String> applied = findApplicantKeys(staff, current);

        return staff.stream()
            .filter(user -> !applied.contains(PersonKeys.email(user.getEmail()))
                && !applied.contains(PersonKeys.student(user.getStudentId(), user.getName())))
            .sorted(Comparator.comparing(User::getName).thenComparing(User::getId))
            .map(user -> new CurrentStaff(
                user, !hasAccepted(accepted.getOrDefault(user.getId(), List.of()), current)))
            .toList();
    }

    /** 운영진 지원 없이 이번 학기 운영진이 된 사람인지. */
    public boolean isAutoAssigned(User user) {
        if (!STAFF_ROLES.contains(user.getUserRole())) {
            return false;
        }
        AdmissionSemester current = currentSemesterService.current();
        List<RecruitCoreApplication> accepted = coreApplicationRepository.findAllByUserIdAndResultStatus(
            user.getId(), RecruitCoreResultStatus.ACCEPTED);
        return isStaff(user, accepted, current) && !hasAccepted(accepted, current);
    }

    private Set<String> findApplicantKeys(List<User> staff, AdmissionSemester current) {
        if (staff.isEmpty()) {
            return Set.of();
        }
        Set<String> emails = staff.stream()
            .map(user -> PersonKeys.email(user.getEmail())).collect(Collectors.toSet());
        Set<String> studentIds = staff.stream()
            .map(user -> user.getStudentId().trim()).collect(Collectors.toSet());
        Set<String> keys = new HashSet<>();
        for (RecruitMember application : recruitMemberRepository.findAllByPeople(current, emails, studentIds)) {
            keys.add(PersonKeys.email(application.getEmail()));
            keys.add(PersonKeys.student(application.getStudentId(), application.getName()));
        }
        return keys;
    }

    private static boolean isStaff(User user, List<RecruitCoreApplication> accepted, AdmissionSemester current) {
        return !user.isWithdrawn() && accepted.stream().noneMatch(application ->
            application.getRoleBefore() != null
                && !UserRole.hasAtLeast(application.getRoleBefore(), UserRole.CORE)
                && AdmissionSemester.fromLabel(application.getSession()).filter(current::isBefore).isPresent());
    }

    private static boolean hasAccepted(List<RecruitCoreApplication> accepted, AdmissionSemester current) {
        return accepted.stream().anyMatch(application -> application.getSession().equals(current.label()));
    }
}
