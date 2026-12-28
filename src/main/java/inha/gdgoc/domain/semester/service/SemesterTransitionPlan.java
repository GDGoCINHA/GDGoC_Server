package inha.gdgoc.domain.semester.service;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.entity.SemesterRoster;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 전환하면 누가 어떤 역할이 되고 누가 지난 학기 명단에 남는지 정한다. 저장은 하지 않는다.
 *
 * <p>미리보기와 실제 전환이 같은 계산을 쓰도록 한곳에 둔다.
 */
final class SemesterTransitionPlan {

    /** 전환 뒤 역할과 팀. */
    record Assignment(UserRole role, TeamType team) {

        private static final Assignment GUEST = new Assignment(UserRole.GUEST, null);
    }

    private final AdmissionSemester from;
    private final List<User> users;
    private final Map<Long, RecruitCoreApplication> acceptedByUserId;
    private final Map<Long, TeamType> leadTeams;

    /**
     * @param users 전체 계정
     * @param accepted 새 학기 운영진 합격 지원서
     * @param leadTeams 새 학기 LEAD 로 지정한 계정과 팀
     */
    SemesterTransitionPlan(
        AdmissionSemester from,
        List<User> users,
        List<RecruitCoreApplication> accepted,
        Map<Long, TeamType> leadTeams) {
        this.from = from;
        this.users = users;
        this.acceptedByUserId = accepted.stream()
            .collect(Collectors.toMap(a -> a.getUser().getId(), Function.identity(), (first, second) -> second));
        this.leadTeams = leadTeams;
    }

    /** ORGANIZER·ADMIN 은 그대로 둔다. 나머지는 지정한 LEAD 와 합격자를 빼고 모두 GUEST 가 된다. */
    Assignment after(User user) {
        if (UserRole.hasAtLeast(user.getUserRole(), UserRole.ORGANIZER)) {
            return new Assignment(user.getUserRole(), user.getTeam());
        }
        TeamType leadTeam = leadTeams.get(user.getId());
        if (leadTeam != null) {
            return new Assignment(UserRole.LEAD, leadTeam);
        }
        if (isEffectivelyAccepted(user)) {
            TeamType team = user.getTeam() != null
                ? user.getTeam()
                : teamOf(acceptedByUserId.get(user.getId()));
            return new Assignment(UserRole.CORE, team);
        }
        return Assignment.GUEST;
    }

    /**
     * 지난 학기 명단. GUEST 가 아니었던 계정과, 회비를 냈지만 아직 MEMBER 가 아닌 지원자를 남긴다.
     *
     * <p>새 학기 합격자는 합격하는 순간 CORE 가 되었으므로 합격 전 역할로 적는다. 합격 전에 GUEST 였으면 지난
     * 학기 사람이 아니라서 뺀다.
     */
    List<SemesterRoster> roster(List<RecruitMember> paidApplications) {
        List<SemesterRoster> rows = new ArrayList<>();
        Map<Long, SemesterRoster> rowByUserId = new HashMap<>();
        for (User user : users) {
            Assignment before = before(user);
            if (before.role() == UserRole.GUEST) {
                continue;
            }
            SemesterRoster row =
                SemesterRoster.of(from, user, before.role(), before.team(), after(user).role());
            rows.add(row);
            rowByUserId.put(user.getId(), row);
        }

        AccountFinder accounts = new AccountFinder(users);
        Set<Long> linked = new HashSet<>();
        for (RecruitMember application : paidApplications) {
            User account = accounts.find(application)
                // 한 계정에 지원서가 둘이면 두 번째는 계정 없이 남긴다. 명단은 계정마다 한 줄이다.
                .filter(found -> linked.add(found.getId()))
                .orElse(null);
            SemesterRoster existing = account == null ? null : rowByUserId.get(account.getId());
            if (existing != null) {
                existing.linkPaidApplication(application.getId());
            } else {
                rows.add(SemesterRoster.ofPaidApplicant(
                    application, account, account == null ? null : after(account).role()));
            }
        }
        return rows;
    }

    /** 전환 전 역할과 팀. */
    private Assignment before(User user) {
        RecruitCoreApplication application = acceptedByUserId.get(user.getId());
        if (application != null && application.getRoleBefore() != null && isEffectivelyAccepted(user)) {
            return new Assignment(application.getRoleBefore(), application.getTeamBefore());
        }
        return new Assignment(user.getUserRole(), user.getTeam());
    }

    /** 합격한 뒤 운영진이 직접 역할을 내린 사람은 합격이 취소된 것으로 본다. */
    private boolean isEffectivelyAccepted(User user) {
        return acceptedByUserId.containsKey(user.getId())
            && UserRole.hasAtLeast(user.getUserRole(), UserRole.CORE);
    }

    private static TeamType teamOf(RecruitCoreApplication application) {
        try {
            return TeamType.from(application.getTeam());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** 지원서의 계정을 찾는다. 내 지원서 조회(RecruitMemberService)와 같은 기준이다. */
    private static final class AccountFinder {

        private final Map<String, User> byEmail = new HashMap<>();
        private final Map<String, User> byStudent = new HashMap<>();

        private AccountFinder(List<User> users) {
            for (User user : users) {
                byEmail.putIfAbsent(emailKey(user.getEmail()), user);
                byStudent.putIfAbsent(studentKey(user.getStudentId(), user.getName()), user);
            }
        }

        private Optional<User> find(RecruitMember application) {
            return Optional.ofNullable(byEmail.get(emailKey(application.getEmail())))
                .or(() -> Optional.ofNullable(
                    byStudent.get(studentKey(application.getStudentId(), application.getName()))));
        }

        private static String emailKey(String email) {
            return email.trim().toLowerCase(Locale.ROOT);
        }

        /** 학번만 같으면 오타로 남의 계정에 이어질 수 있어 이름까지 본다. */
        private static String studentKey(String studentId, String name) {
            return studentId.trim() + "/" + name.replaceAll("\\s+", "");
        }
    }
}
