package inha.gdgoc.domain.semester.service;

import inha.gdgoc.domain.club.term.dto.ClubTermRollOverPreview;
import inha.gdgoc.domain.club.term.service.ClubTermService;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.recruit.member.repository.StaffPaymentRepository;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest;
import inha.gdgoc.domain.semester.dto.response.CurrentSemesterResponse;
import inha.gdgoc.domain.semester.dto.response.SemesterTransitionPreviewResponse;
import inha.gdgoc.domain.semester.dto.response.SemesterTransitionPreviewResponse.AcceptedStaff;
import inha.gdgoc.domain.semester.dto.response.SemesterTransitionResponse;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.entity.SemesterRoster;
import inha.gdgoc.domain.semester.enums.SemesterStatus;
import inha.gdgoc.domain.semester.exception.SemesterErrorCode;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.semester.repository.SemesterRosterRepository;
import inha.gdgoc.domain.semester.service.SemesterTransitionPlan.Assignment;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.audit.AuditDetail;
import inha.gdgoc.global.exception.BusinessException;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 학기 전환. 지난 학기 명단을 보존하고, 부원과 운영진을 GUEST 로 돌리고, 새 학기를 연다.
 *
 * <p>한 트랜잭션이다. 중간에 실패하면 아무것도 바뀌지 않는다. 되돌리는 버튼은 없으며 절차는
 * docs/SEMESTER_TRANSITION.md 에 있다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SemesterTransitionService {

    /** 전환할 때 지정할 수 있는 역할. ORGANIZER 이상은 유저 관리에서 바꾼다. */
    private static final Set<UserRole> DESIGNATABLE = Set.of(UserRole.CORE, UserRole.LEAD);

    private final SemesterRepository semesterRepository;
    private final SemesterRosterRepository rosterRepository;
    private final UserRepository userRepository;
    private final RecruitMemberRepository recruitMemberRepository;
    private final StaffPaymentRepository staffPaymentRepository;
    private final RecruitCoreApplicationRepository recruitCoreApplicationRepository;
    private final ClubTermService clubTermService;

    @Transactional(readOnly = true)
    public SemesterTransitionPreviewResponse preview() {
        AdmissionSemester from = semesterRepository.findByStatus(SemesterStatus.ACTIVE)
            .orElseThrow(() -> new BusinessException(SemesterErrorCode.SEMESTER_NOT_FOUND))
            .getCode();
        AdmissionSemester to = nextOf(from);

        List<User> users = userRepository.findAll();
        List<RecruitCoreApplication> accepted = findAccepted(to);
        SemesterTransitionPlan plan = new SemesterTransitionPlan(from, users, accepted, Map.of());
        List<SemesterRoster> roster = findRoster(plan, from);
        ClubTermRollOverPreview clubs = clubTermService.previewRollOver(clubTermName(to));

        List<User> active = users.stream().filter(user -> !user.isGuest()).toList();
        return new SemesterTransitionPreviewResponse(
            CurrentSemesterResponse.from(from),
            CurrentSemesterResponse.from(to),
            roster.size(),
            roster.stream().filter(row -> row.getUserId() == null).count(),
            countByRole(active.stream()
                .filter(user -> plan.after(user).role() == UserRole.GUEST).map(User::getUserRole)),
            countByRole(active.stream()
                .map(User::getUserRole).filter(role -> UserRole.hasAtLeast(role, UserRole.ORGANIZER))),
            accepted.stream()
                .map(application -> acceptedStaff(application, plan))
                .sorted(Comparator.comparing(AcceptedStaff::name))
                .toList(),
            recruitCoreApplicationRepository.countBySessionAndResultStatusIn(to.label(), RecruitCoreResultStatus.UNDECIDED),
            clubs.closingTerms(),
            clubs.unconfirmedClubs(),
            clubs.pendingActivities());
    }

    @Transactional
    public SemesterTransitionResponse transition(SemesterTransitionRequest request, Long actorId) {
        AdmissionSemester from = request.from();
        AdmissionSemester to = request.to();
        // 학기를 먼저 잠근다. 로그인 승격·입금·합격 처리가 이 잠금을 기다리므로, 뒤에 읽는 사용자가 마지막 값이다.
        Semester current = semesterRepository.findByStatusForUpdate(SemesterStatus.ACTIVE)
            .filter(semester -> semester.getCode() == from)
            .orElseThrow(() -> new BusinessException(SemesterErrorCode.SEMESTER_ALREADY_CHANGED));
        if (nextOf(from) != to) {
            throw new BusinessException(SemesterErrorCode.INVALID_NEXT_SEMESTER);
        }

        List<User> users = userRepository.findAllForUpdate();
        List<RecruitCoreApplication> accepted = findAccepted(to);
        fillPreviousRoles(request.previousRoles(), accepted);
        SemesterTransitionPlan plan = new SemesterTransitionPlan(
            from, users, accepted, designatedStaff(request.staff(), users));

        // 역할을 바꾸기 전에 명단부터 남긴다.
        List<SemesterRoster> roster = rosterRepository.saveAll(findRoster(plan, from));
        for (User user : users) {
            Assignment after = plan.after(user);
            user.changeRole(after.role());
            user.changeTeam(after.team());
        }

        Instant now = Instant.now();
        clubTermService.rollOver(clubTermName(to), now);
        current.close(actorId, now);
        // ACTIVE 는 하나뿐이라 닫은 것을 먼저 반영해야 새 학기를 넣을 수 있다.
        semesterRepository.saveAndFlush(current);
        semesterRepository.saveAndFlush(Semester.start(to, now));

        Map<UserRole, Long> rolesAfter =
            countByRole(roster.stream().map(SemesterRoster::getRoleAfter).filter(Objects::nonNull));
        AuditDetail.change("학기", from.label(), to.label());
        AuditDetail.put("전환 뒤 인원", rolesAfter);
        log.warn("[semester] 학기 전환 - from={}, to={}, roster={}, rolesAfter={}, by={}",
            from, to, roster.size(), rolesAfter, actorId);
        return new SemesterTransitionResponse(
            CurrentSemesterResponse.from(from), CurrentSemesterResponse.from(to), roster.size(), rolesAfter);
    }

    private static AdmissionSemester nextOf(AdmissionSemester from) {
        return from.next()
            .orElseThrow(() -> new BusinessException(SemesterErrorCode.INVALID_NEXT_SEMESTER));
    }

    private static String clubTermName(AdmissionSemester semester) {
        return semester.label() + "학기";
    }

    private List<RecruitCoreApplication> findAccepted(AdmissionSemester to) {
        return recruitCoreApplicationRepository.findAllWithUser(to.label(), RecruitCoreResultStatus.ACCEPTED);
    }

    private List<SemesterRoster> findRoster(SemesterTransitionPlan plan, AdmissionSemester from) {
        List<SemesterRoster> roster =
            plan.roster(recruitMemberRepository.findAllByAdmissionSemesterAndIsPayedTrueOrderById(from));
        Set<Long> paidStaff = staffPaymentRepository.findPaidUserIds(from);
        roster.stream()
            .filter(row -> row.getUserId() != null && paidStaff.contains(row.getUserId()))
            .forEach(SemesterRoster::markPaid);
        return roster;
    }

    /**
     * 없거나 탈퇴한 사용자, 중복 지정, ORGANIZER·ADMIN 지정, CORE·LEAD 가 아닌 역할은 거절한다. 조용히 빼면 운영진 없이
     * 전환된다.
     */
    private static Map<Long, Assignment> designatedStaff(
        List<SemesterTransitionRequest.Staff> staff, List<User> users) {
        Map<Long, User> userById = users.stream().collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, Assignment> designated = new HashMap<>();
        for (SemesterTransitionRequest.Staff entry : staff) {
            User user = userById.get(entry.userId());
            if (user == null
                || user.isWithdrawn()
                || UserRole.hasAtLeast(user.getUserRole(), UserRole.ORGANIZER)
                || !DESIGNATABLE.contains(entry.role())
                || designated.put(entry.userId(), new Assignment(entry.role(), entry.team())) != null) {
                throw new BusinessException(SemesterErrorCode.INVALID_STAFF);
            }
        }
        return designated;
    }

    /** 합격 전 역할이 비어 있는 합격자에게만 채운다. 이미 기록된 역할은 덮어쓰지 않는다. */
    private static void fillPreviousRoles(
        List<SemesterTransitionRequest.PreviousRole> previousRoles, List<RecruitCoreApplication> accepted) {
        Map<Long, RecruitCoreApplication> unknown = accepted.stream()
            .filter(application -> application.getRoleBefore() == null)
            .collect(Collectors.toMap(a -> a.getUser().getId(), Function.identity(), (first, second) -> second));
        for (SemesterTransitionRequest.PreviousRole entry : previousRoles) {
            RecruitCoreApplication application = unknown.remove(entry.userId());
            if (application == null || UserRole.hasAtLeast(entry.role(), UserRole.ORGANIZER)) {
                throw new BusinessException(SemesterErrorCode.INVALID_PREVIOUS_ROLE);
            }
            TeamType team = UserRole.hasAtLeast(entry.role(), UserRole.CORE)
                ? application.getUser().getTeam()
                : null;
            application.recordApplicantBefore(entry.role(), team);
        }
    }

    private static AcceptedStaff acceptedStaff(
        RecruitCoreApplication application, SemesterTransitionPlan plan) {
        User user = application.getUser();
        Assignment after = plan.after(user);
        return new AcceptedStaff(
            user.getId(), user.getName(), after.team(), application.getRoleBefore(), after.role());
    }

    private static Map<UserRole, Long> countByRole(Stream<UserRole> roles) {
        return roles.collect(Collectors.groupingBy(
            Function.identity(), () -> new EnumMap<>(UserRole.class), Collectors.counting()));
    }
}
