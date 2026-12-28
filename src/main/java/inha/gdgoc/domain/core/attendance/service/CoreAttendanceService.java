package inha.gdgoc.domain.core.attendance.service;

import inha.gdgoc.domain.core.attendance.dto.response.DateListResponse;
import inha.gdgoc.domain.core.attendance.dto.response.DaySummaryResponse;
import inha.gdgoc.domain.core.attendance.dto.response.MemberResponse;
import inha.gdgoc.domain.core.attendance.dto.response.TeamResponse;
import inha.gdgoc.domain.core.attendance.entity.Meeting;
import inha.gdgoc.domain.core.attendance.enums.AttendanceStatus;
import inha.gdgoc.domain.core.attendance.repository.AttendanceRecordRepository;
import inha.gdgoc.domain.core.attendance.repository.MeetingRepository;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.repository.SemesterRosterRepository;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CoreAttendanceService {

    private static final List<UserRole> STAFF_ROLES = List.of(UserRole.CORE, UserRole.LEAD, UserRole.ORGANIZER);

    private final MeetingRepository meetingRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final UserRepository userRepository;
    private final SemesterRosterRepository semesterRosterRepository;
    private final CurrentSemesterService currentSemesterService;

    /* ===================== Meetings (dates) ===================== */

    private static String escape(String s) {
        if (s == null) return "";
        String needsQuote = ",\"\n";
        boolean mustQuote = s.chars().anyMatch(ch -> needsQuote.indexOf(ch) >= 0);
        if (!mustQuote) return s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    @Transactional(readOnly = true)
    public DateListResponse getDates(AdmissionSemester semesterOrNull) {
        AdmissionSemester semester = semesterOrCurrent(semesterOrNull);
        List<String> dates = meetingRepository.findAllBySemesterOrderByMeetingDateAsc(semester)
                .stream()
                .sorted(Comparator.comparing(Meeting::getMeetingDate).reversed())
                .map(m -> m.getMeetingDate().toString())
                .toList();
        return new DateListResponse(dates, semester, !currentSemesterService.isClosed(semester));
    }

    @Transactional
    public void addDate(String date) {
        LocalDate d = LocalDate.parse(date);
        ensureEditableMeetingAndGetId(d);
    }

    /* ===================== Teams ===================== */

    @Transactional
    public void deleteDate(String date) {
        LocalDate d = LocalDate.parse(date);
        meetingRepository.findByMeetingDate(d).ifPresent(m -> {
            currentSemesterService.requireOpen(m.getSemester());
            // FK ON DELETE CASCADE라면 meeting만 지우면 attendance도 함께 삭제됨
            meetingRepository.deleteById(m.getId());
        });
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> getTeamsForLead(TeamType leadTeam) {
        var roles = List.of(UserRole.CORE, UserRole.LEAD);
        List<User> users = userRepository.findByTeamAndUserRoleIn(leadTeam, roles);
        return toTeamResponsesGrouped(users);
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> getTeamsForOrganizerOrAdmin() {
        var roles = List.of(UserRole.CORE, UserRole.LEAD, UserRole.ORGANIZER);
        List<User> users = userRepository.findByUserRoleIn(roles);
        return toTeamResponsesGrouped(users);
    }

    public boolean isTeamScoped(UserRole role, TeamType team) {
        if (role == UserRole.CORE) {
            return team != null;
        }
        return role == UserRole.LEAD && team != TeamType.HR;
    }

    public TeamType resolveEffectiveTeam(UserRole role, TeamType principalTeam, TeamType requestedTeam) {
        return isTeamScoped(role, principalTeam) ? requireTeam(principalTeam) : requestedTeam;
    }

    /* ===================== Attendance ===================== */

    private List<TeamResponse> toTeamResponsesGrouped(List<User> users) {
        Map<TeamType, List<User>> grouped = users.stream()
                .filter(u -> u.getTeam() != null)
                .collect(Collectors.groupingBy(User::getTeam, LinkedHashMap::new, Collectors.toList()));

        return grouped.entrySet().stream().map(e -> {
            TeamType team = e.getKey();
            List<MemberResponse> members = e.getValue()
                    .stream()
                    .sorted(Comparator.comparing(User::getName))
                    .map(u -> new MemberResponse(String.valueOf(u.getId()), u.getName()))
                    .toList();
            return new TeamResponse(team.name(), team.getLabel(), members);
        }).toList();
    }

    /**
     * 주어진 userIds 중 team 소속만 골라냄
     */
    @Transactional(readOnly = true)
    public UserIdValidationResult filterUserIdsNotInTeam(TeamType team, List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return new UserIdValidationResult(List.of(), List.of());
        }
        var users = userRepository.findAllById(userIds);
        var inTeam = new HashSet<Long>();
        for (var u : users) {
            if (u.getTeam() == team) inTeam.add(u.getId());
        }
        List<Long> valid = userIds.stream().filter(inTeam::contains).toList();
        List<Long> invalid = userIds.stream().filter(id -> !inTeam.contains(id)).toList();
        return new UserIdValidationResult(valid, invalid);
    }

    /**
     * 배치로 출석 상태 반영 (고성능 UPSERT)
     */
    @Transactional
    public long setAttendance(String date, List<Long> userIds, AttendanceStatus status) {
        if (userIds == null || userIds.isEmpty()) return 0L;

        LocalDate d = LocalDate.parse(date);
        Long meetingId = ensureEditableMeetingAndGetId(d);

        Long[] arr = userIds.toArray(Long[]::new); // ✅ List -> Array
        int affected = attendanceRecordRepository.upsertBatchByMeetingId(meetingId, arr, status.name());
        return Math.max(affected, 0);
    }

    @Transactional
    public AttendanceUpdateResult saveAttendanceSnapshot(
            String date,
            List<Long> userIds,
            AttendanceStatus status,
            UserRole role,
            TeamType principalTeam
    ) {
        if (isTeamScoped(role, principalTeam)) {
            TeamType myTeam = requireTeam(principalTeam);
            UserIdValidationResult validation = filterUserIdsNotInTeam(myTeam, userIds);
            if (validation.validIds().isEmpty()) {
                return new AttendanceUpdateResult(0L, validation.invalidIds());
            }
            long updated = setAttendance(date, validation.validIds(), status);
            return new AttendanceUpdateResult(updated, validation.invalidIds());
        }

        long updated = setAttendance(date, userIds, status);
        return new AttendanceUpdateResult(updated, List.of());
    }

    /**
     * 특정 날짜에 대해 팀원 + 현재 출석 여부 목록
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMembersWithPresence(String date, TeamType teamOrNull) {
        LocalDate d = LocalDate.parse(date);
        Map<Long, AttendanceStatus> day = getStatusMap(d);

        return staffOf(semesterOf(d), teamOrNull).stream().map(u -> {
            AttendanceStatus status = day.getOrDefault(u.userId(), AttendanceStatus.ABSENT);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("userId", String.valueOf(u.userId()));
            row.put("name", u.name());
            row.put("team", u.team().getLabel());
            row.put("status", status.name());
            row.put("statusLabel", status.getLabel());
            row.put("lastModifiedAt", null); // 추후 updatedAt/updatedBy 확장 시 채우기
            return row;
        }).toList();
    }

    /**
     * userIds 로부터 단일 팀을 추론 (다르면 empty)
     */
    @Transactional(readOnly = true)
    public Optional<TeamType> inferTeamFromUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) return Optional.empty();
        var users = userRepository.findAllById(userIds).stream().filter(u -> u.getTeam() != null).toList();
        if (users.isEmpty()) return Optional.empty();

        TeamType first = users.get(0).getTeam();
        boolean same = users.stream().allMatch(u -> first == u.getTeam());
        return same ? Optional.of(first) : Optional.empty();
    }

    /* ===================== Summary ===================== */

    @Transactional(readOnly = true)
    public DaySummaryResponse summary(String date, TeamType teamForLeadOrNull) {
        LocalDate d = LocalDate.parse(date);
        Map<Long, AttendanceStatus> day = getStatusMap(d);

        Map<TeamType, List<Staff>> byTeam = staffOf(semesterOf(d), teamForLeadOrNull).stream()
                .collect(Collectors.groupingBy(Staff::team, LinkedHashMap::new, Collectors.toList()));

        var perTeam = byTeam.entrySet().stream().map(e -> {
            TeamType team = e.getKey();
            List<Staff> us = e.getValue();
            long present = countStatus(us, day, AttendanceStatus.PRESENT);
            long late = countStatus(us, day, AttendanceStatus.LATE);
            long preArranged = countStatus(us, day, AttendanceStatus.PRE_ARRANGED);
            long absent = countStatus(us, day, AttendanceStatus.ABSENT);
            return new DaySummaryResponse.TeamSummary(team.name(), team.getLabel(), present, late, preArranged, absent, us.size());
        }).sorted(Comparator.comparing(DaySummaryResponse.TeamSummary::getTeamName)).toList();

        long present = perTeam.stream().mapToLong(DaySummaryResponse.TeamSummary::getPresent).sum();
        long late = perTeam.stream().mapToLong(DaySummaryResponse.TeamSummary::getLate).sum();
        long preArranged = perTeam.stream().mapToLong(DaySummaryResponse.TeamSummary::getPreArranged).sum();
        long absent = perTeam.stream().mapToLong(DaySummaryResponse.TeamSummary::getAbsent).sum();
        long total = perTeam.stream().mapToLong(DaySummaryResponse.TeamSummary::getTotal).sum();

        return new DaySummaryResponse(date, perTeam, present, late, preArranged, absent, total);
    }

    /**
     * 요약 CSV 생성 (UTF-8)
     */
    @Transactional(readOnly = true)
    public String buildSummaryCsv(String date, TeamType teamOrNull) {
        DaySummaryResponse s = summary(date, teamOrNull);
        StringBuilder sb = new StringBuilder();
        sb.append("date,team_id,team_name,present,late,pre_arranged,absent,total\n");
        for (var t : s.getPerTeam()) {
            sb.append(escape(date))
                    .append(',')
                    .append(escape(t.getTeamId()))
                    .append(',')
                    .append(escape(t.getTeamName()))
                    .append(',')
                    .append(t.getPresent())
                    .append(',')
                    .append(t.getLate())
                    .append(',')
                    .append(t.getPreArranged())
                    .append(',')
                    .append(t.getAbsent())
                    .append(',')
                    .append(t.getTotal())
                    .append('\n');
        }
        sb.append(escape(date))
                .append(',')
                .append("ALL")
                .append(',')
                .append("전체")
                .append(',')
                .append(s.getPresent())
                .append(',')
                .append(s.getLate())
                .append(',')
                .append(s.getPreArranged())
                .append(',')
                .append(s.getAbsent())
                .append(',')
                .append(s.getTotal())
                .append('\n');

        return new String(sb.toString().getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public String buildFullMatrixCsv(TeamType teamOrNull, AdmissionSemester semesterOrNull) {
        AdmissionSemester semester = semesterOrCurrent(semesterOrNull);
        // 1) 그 학기의 날짜 목록(오름차순)
        List<LocalDate> dates = meetingRepository.findAllBySemesterOrderByMeetingDateAsc(semester)
                .stream()
                .map(Meeting::getMeetingDate)
                .toList();

        // 날짜가 없으면 헤더만
        if (dates.isEmpty()) {
            return "이름,출석,지각,사전 승인,결석\n";
        }

        // 2) 대상 사용자: 그 학기의 CORE/LEAD/ORGANIZER, 팀 필터 적용
        List<Staff> users = staffOf(semester, teamOrNull);

        // 사용자 없으면 헤더만
        if (users.isEmpty()) {
            StringBuilder onlyHeader = new StringBuilder("이름");
            for (LocalDate d : dates) onlyHeader.append(',').append(d);
            onlyHeader.append(",출석,지각,사전 승인,결석\n");
            return new String(onlyHeader.toString().getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
        }

        // 3) 날짜별 출석 상태 맵 수집 (userId -> status)
        List<Map<Long, AttendanceStatus>> presenceByDate = new ArrayList<>(dates.size());
        for (LocalDate d : dates) {
            presenceByDate.add(getStatusMap(d));
        }

        // 4) CSV 빌드
        StringBuilder sb = new StringBuilder();
        // Header
        sb.append("이름");
        for (LocalDate d : dates) {
            sb.append(',').append(d);
        }
        sb.append(",출석,지각,사전 승인,결석\n");

        // Rows
        for (Staff u : users) {
            sb.append(escape(u.name()));
            Long uid = u.userId();

            int present = 0;
            int late = 0;
            int preArranged = 0;
            int absent = 0;

            for (Map<Long, AttendanceStatus> day : presenceByDate) {
                AttendanceStatus status = day.getOrDefault(uid, AttendanceStatus.ABSENT);
                switch (status) {
                    case PRESENT -> present++;
                    case LATE -> late++;
                    case PRE_ARRANGED -> preArranged++;
                    case ABSENT -> absent++;
                }
                sb.append(',').append(escape(status.getLabel()));
            }

            sb.append(',')
                    .append(present)
                    .append(',')
                    .append(late)
                    .append(',')
                    .append(preArranged)
                    .append(',')
                    .append(absent)
                    .append('\n');
        }

        return new String(sb.toString().getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
    }

    /* ===================== helpers ===================== */

    /**
     * date로 meeting을 보장하고 meetingId 반환. 지난 학기 날짜면 409.
     */
    private Long ensureEditableMeetingAndGetId(LocalDate date) {
        return meetingRepository.findByMeetingDate(date)
                .map(m -> {
                    currentSemesterService.requireOpen(m.getSemester());
                    return m.getId();
                })
                .orElseGet(() -> meetingRepository.save(Meeting.builder()
                        .meetingDate(date)
                        .semester(currentSemesterService.current())
                        .build()).getId());
    }

    private AdmissionSemester semesterOrCurrent(AdmissionSemester semesterOrNull) {
        return semesterOrNull != null ? semesterOrNull : currentSemesterService.current();
    }

    private AdmissionSemester semesterOf(LocalDate date) {
        return meetingRepository.findByMeetingDate(date)
                .map(Meeting::getSemester)
                .orElseGet(currentSemesterService::current);
    }

    /**
     * 그 학기의 운영진. 팀이 없는 사람은 빼고 이름순으로 준다.
     *
     * <p>지난 학기는 보존한 명단에서 읽는다. 지금 역할로 그리면 강등된 사람이 옛 출석부에서 사라진다.
     * 전환 체계가 생기기 전 학기는 자기 명단이 없으므로, 그 뒤 가장 가까운 명단을 쓴다.
     */
    private List<Staff> staffOf(AdmissionSemester semester, TeamType teamOrNull) {
        return rosterSemesterFor(semester)
                .map(found -> semesterRosterRepository.findAllBySemesterAndRoleIn(found, STAFF_ROLES).stream()
                        .map(r -> new Staff(r.getUserId(), r.getName(), r.getTeam())))
                .orElseGet(() -> userRepository.findByUserRoleIn(STAFF_ROLES).stream()
                        .map(u -> new Staff(u.getId(), u.getName(), u.getTeam())))
                .filter(s -> s.team() != null && (teamOrNull == null || s.team() == teamOrNull))
                .sorted(Comparator.comparing(Staff::name))
                .toList();
    }

    private Optional<AdmissionSemester> rosterSemesterFor(AdmissionSemester semester) {
        if (!currentSemesterService.isClosed(semester)) {
            return Optional.empty();
        }
        return semesterRosterRepository.findSemesters().stream()
                .filter(candidate -> !candidate.isBefore(semester))
                .min(Comparator.naturalOrder());
    }

    /**
     * 특정 날짜의 출석 맵(userId → status)
     */
    @Transactional(readOnly = true)
    protected Map<Long, AttendanceStatus> getStatusMap(LocalDate date) {
        Map<Long, AttendanceStatus> map = new HashMap<>();
        var meetingOpt = meetingRepository.findByMeetingDate(date);
        if (meetingOpt.isEmpty()) return map;

        Long meetingId = meetingOpt.get().getId();
        attendanceRecordRepository.findPresencePairsByMeetingId(meetingId).forEach(row -> {
            Long uid = ((Number) row[0]).longValue();
            map.put(uid, toAttendanceStatus(row[1]));
        });
        return map;
    }

    private long countStatus(List<Staff> users, Map<Long, AttendanceStatus> day, AttendanceStatus target) {
        return users.stream()
                .filter(u -> day.getOrDefault(u.userId(), AttendanceStatus.ABSENT) == target)
                .count();
    }

    private AttendanceStatus toAttendanceStatus(Object raw) {
        if (raw instanceof AttendanceStatus status) {
            return status;
        }
        if (raw instanceof Enum<?> enumValue) {
            return AttendanceStatus.from(enumValue.name());
        }
        if (raw instanceof String value) {
            return AttendanceStatus.from(value);
        }
        return AttendanceStatus.ABSENT;
    }

    /** 출석부 한 줄의 주인. 지금 사용자일 수도, 지난 학기 명단일 수도 있다. */
    private record Staff(Long userId, String name, TeamType team) {

    }

    public record UserIdValidationResult(List<Long> validIds, List<Long> invalidIds) {

    }

    public record AttendanceUpdateResult(long updatedCount, List<Long> ignoredUserIds) {

    }

    private TeamType requireTeam(TeamType team) {
        if (team == null) {
            throw new IllegalArgumentException("LEAD 권한 토큰에 team 정보가 없습니다.");
        }
        return team;
    }
}
