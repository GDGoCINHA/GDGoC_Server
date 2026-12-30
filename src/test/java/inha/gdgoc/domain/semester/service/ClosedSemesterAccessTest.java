package inha.gdgoc.domain.semester.service;

import static inha.gdgoc.domain.semester.SemesterFixtures.application;
import static inha.gdgoc.domain.semester.SemesterFixtures.signIn;
import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import inha.gdgoc.domain.club.activity.entity.ClubActivity;
import inha.gdgoc.domain.club.activity.repository.ClubActivityRepository;
import inha.gdgoc.domain.club.club.dto.request.AdminClubUpdateRequest;
import inha.gdgoc.domain.club.club.dto.request.ClubUpdateRequest;
import inha.gdgoc.domain.club.club.dto.response.ClubSummaryResponse;
import inha.gdgoc.domain.club.club.entity.Club;
import inha.gdgoc.domain.club.club.entity.ClubTerm;
import inha.gdgoc.domain.club.club.enums.ClubCategory;
import inha.gdgoc.domain.club.club.repository.ClubRepository;
import inha.gdgoc.domain.club.club.repository.ClubTermRepository;
import inha.gdgoc.domain.club.club.service.ClubDeleteService;
import inha.gdgoc.domain.club.club.service.ClubService;
import inha.gdgoc.domain.club.common.exception.ClubErrorCode;
import inha.gdgoc.domain.club.completion.dto.request.ClubCompletionDecisionRequest;
import inha.gdgoc.domain.club.completion.enums.ClubCompletionStatus;
import inha.gdgoc.domain.club.completion.service.ClubCompletionService;
import inha.gdgoc.domain.club.feed.service.ClubFeedService;
import inha.gdgoc.domain.club.member.entity.ClubMember;
import inha.gdgoc.domain.club.member.repository.ClubMemberRepository;
import inha.gdgoc.domain.club.member.service.ClubMemberService;
import inha.gdgoc.domain.club.post.dto.request.ClubPostRequest;
import inha.gdgoc.domain.club.post.enums.ClubPostCategory;
import inha.gdgoc.domain.club.post.service.ClubPostService;
import inha.gdgoc.domain.club.reaction.enums.ClubTargetType;
import inha.gdgoc.domain.club.reaction.service.ClubReactionService;
import inha.gdgoc.domain.club.review.service.ClubReviewService;
import inha.gdgoc.domain.club.schedule.service.ClubScheduleService;
import inha.gdgoc.domain.core.attendance.dto.response.DateListResponse;
import inha.gdgoc.domain.core.attendance.entity.AttendanceRecord;
import inha.gdgoc.domain.core.attendance.entity.Meeting;
import inha.gdgoc.domain.core.attendance.enums.AttendanceStatus;
import inha.gdgoc.domain.core.attendance.repository.AttendanceRecordRepository;
import inha.gdgoc.domain.core.attendance.repository.MeetingRepository;
import inha.gdgoc.domain.core.attendance.service.CoreAttendanceService;
import inha.gdgoc.domain.recruit.member.alert.dto.request.RecruitMemberAlertRequest;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertRepository;
import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertService;
import inha.gdgoc.domain.recruit.member.controller.RecruitMemberController;
import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.resource.service.S3Service;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.exception.SemesterErrorCode;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import inha.gdgoc.global.exception.GlobalErrorCode;
import inha.gdgoc.global.exception.ErrorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

/**
 * 전환한 뒤 지난 학기 정보가 운영진에게만 보이고 아무도 고치지 못하는지 검증한다.
 *
 * <p>핵심은 옛 리더다. 새 학기에 다시 MEMBER 가 되어도 지난 학기 소모임 권한이 살아나면 안 된다.
 */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class ClosedSemesterAccessTest {

    private static final AdmissionSemester OLD = AdmissionSemester.Y26_2;
    private static final AdmissionSemester NEW = AdmissionSemester.Y27_1;
    private static final LocalDate OLD_DATE = LocalDate.of(2026, 11, 3);
    private static final PageRequest PAGE = PageRequest.of(0, 20);

    @Autowired private SemesterTransitionService transitionService;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ClubTermRepository clubTermRepository;
    @Autowired private ClubRepository clubRepository;
    @Autowired private ClubMemberRepository clubMemberRepository;
    @Autowired private ClubActivityRepository clubActivityRepository;
    @Autowired private ClubService clubService;
    @Autowired private ClubDeleteService clubDeleteService;
    @Autowired private ClubMemberService clubMemberService;
    @Autowired private ClubPostService clubPostService;
    @Autowired private ClubFeedService clubFeedService;
    @Autowired private ClubScheduleService clubScheduleService;
    @Autowired private ClubReactionService clubReactionService;
    @Autowired private ClubReviewService clubReviewService;
    @Autowired private ClubCompletionService clubCompletionService;
    @Autowired private CoreAttendanceService attendanceService;
    @Autowired private MeetingRepository meetingRepository;
    @Autowired private AttendanceRecordRepository attendanceRecordRepository;
    @Autowired private RecruitMemberRepository recruitMemberRepository;
    @Autowired private RecruitMemberAlertRepository alertRepository;
    @Autowired private RecruitMemberAlertService alertService;
    @Autowired private RecruitMemberController recruitMemberController;
    @MockitoBean private S3Service s3Service;

    private User leader;
    private User core;
    private Club club;
    private ClubActivity activity;

    @BeforeEach
    void setUp() {
        recruitMemberRepository.deleteAll();
        semesterRepository.save(Semester.start(OLD, Instant.parse("2026-08-01T00:00:00Z")));
        leader = userRepository.save(user("0001", UserRole.MEMBER, null));
        core = userRepository.save(user("0002", UserRole.CORE, TeamType.TECH));

        ClubTerm term = clubTermRepository.save(ClubTerm.create("2026-2학기", new BigDecimal("0.50")));
        club = Club.create(
            term, leader, "지난 소모임", ClubCategory.ETC, "요약", null, null, null, null, null, null, null);
        club.approve();
        clubRepository.save(club);
        clubMemberRepository.save(ClubMember.founder(club, leader, Instant.now()));
        activity = clubActivityRepository.save(
            ClubActivity.create(club, null, OLD_DATE, "내용", null, leader.getId(), Instant.now()));

        Meeting meeting = meetingRepository.save(Meeting.builder().meetingDate(OLD_DATE).semester(OLD).build());
        attendanceRecordRepository.save(
            AttendanceRecord.builder().meeting(meeting).user(core).status(AttendanceStatus.PRESENT).build());
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 옛_리더가_다시_부원이_되어도_지난_학기_소모임은_보이지_않는다() {
        transition();
        Long id = club.getId();
        Long leaderId = leader.getId();
        signIn(leaderId, UserRole.MEMBER, null);

        assertThat(clubService.findMine(leaderId)).isEmpty();
        assertThat(search(null, false)).isEmpty();
        assertThat(clubFeedService.globalFeed(leaderId, 0, 20).getContent()).isEmpty();
        assertNotFound(() -> clubService.getDetail(id, leaderId, false));
        assertNotFound(() -> clubMemberService.findActive(id, leaderId, false));
        assertNotFound(() -> clubMemberService.findPending(id, leaderId));
        assertNotFound(() -> clubFeedService.teamFeed(id, leaderId, false, 0, 20));
        assertNotFound(() -> clubScheduleService.list(id, leaderId, false, true));
        assertNotFound(() -> clubCompletionService.getCompletion(id));
        assertNotFound(() -> clubService.update(id, leaderId, emptyUpdate()));
        assertNotFound(() -> clubPostService.create(id, leaderId, post()));
        assertNotFound(() -> clubReactionService.like(ClubTargetType.ACTIVITY, activity.getId(), leaderId));
    }

    @Test
    void 비로그인에게도_지난_학기_소모임은_보이지_않는다() {
        transition();
        SecurityContextHolder.clearContext();

        assertNotFound(() -> clubService.getDetail(club.getId(), null, false));
    }

    @Test
    void 운영진은_지난_학기_소모임을_읽을_수_있지만_목록에는_섞이지_않는다() {
        transition();
        signIn(core.getId(), UserRole.CORE, TeamType.TECH);

        assertThat(clubService.getDetail(club.getId(), core.getId(), true).name()).isEqualTo("지난 소모임");
        assertThat(clubMemberService.findActive(club.getId(), core.getId(), true)).hasSize(1);
        assertThat(search(null, true)).isEmpty();
        assertThat(search(club.getTerm().getId(), true)).extracting(ClubSummaryResponse::name)
            .containsExactly("지난 소모임");
        assertThat(clubReviewService.findQueue(null, null)).isEmpty();
    }

    @Test
    void 운영진도_지난_학기_소모임을_고치거나_지울_수_없다() {
        transition();
        Long id = club.getId();
        signIn(core.getId(), UserRole.CORE, TeamType.TECH);

        assertTermClosed(() -> clubDeleteService.deleteByStaff(id));
        assertTermClosed(() -> clubService.updateByStaff(id, new AdminClubUpdateRequest(emptyUpdate(), null, null)));
        assertTermClosed(() -> clubMemberService.changeLeaderByStaff(id, core.getId()));
        assertTermClosed(() -> clubMemberService.addMembers(id, core.getId(), true, List.of(core.getId())));
        assertTermClosed(() -> clubReviewService.approve(activity.getId(), core.getId()));
        assertTermClosed(() -> clubCompletionService.confirm(
            id, core.getId(), new ClubCompletionDecisionRequest(ClubCompletionStatus.COMPLETED, null)));
        assertTermClosed(
            () -> clubReactionService.comment(ClubTargetType.ACTIVITY, activity.getId(), core.getId(), "댓글"));
        assertThat(clubRepository.findById(id)).isPresent();
    }

    @Test
    void 전환_전에는_지금처럼_쓸_수_있다() {
        signIn(leader.getId(), UserRole.MEMBER, null);

        assertThat(search(null, false)).hasSize(1);
        assertThat(clubService.findMine(leader.getId())).hasSize(1);
        assertThat(clubPostService.create(club.getId(), leader.getId(), post())).isNotNull();
    }

    @Test
    void 지난_학기_출석부는_그때_명단으로_보이고_고칠_수_없다() {
        transition();
        String date = OLD_DATE.toString();

        assertThat(attendanceService.getMembersWithPresence(date, null))
            .extracting(row -> row.get("name"), row -> row.get("team"), row -> row.get("status"))
            .containsExactly(tuple("사용자0002", "TECH", "PRESENT"));
        assertThat(attendanceService.summary(date, null).getPresent()).isEqualTo(1);
        assertThat(attendanceService.buildFullMatrixCsv(null, OLD)).contains("사용자0002");

        assertSemesterClosed(() -> attendanceService.deleteDate(date));
        assertSemesterClosed(() -> attendanceService.addDate(date));
        assertSemesterClosed(
            () -> attendanceService.setAttendance(date, List.of(core.getId()), AttendanceStatus.ABSENT));
        assertThat(meetingRepository.findByMeetingDate(OLD_DATE)).isPresent();
    }

    @Test
    void 새_학기_출석부는_새_날짜만_보여_준다() {
        transition();
        attendanceService.addDate("2027-03-02");

        DateListResponse current = attendanceService.getDates(null);
        DateListResponse past = attendanceService.getDates(OLD);

        assertThat(current.getDates()).containsExactly("2027-03-02");
        assertThat(current.getSemester()).isEqualTo(NEW);
        assertThat(current.isEditable()).isTrue();
        assertThat(past.getDates()).containsExactly(OLD_DATE.toString());
        assertThat(past.isEditable()).isFalse();
    }

    // 전환 체계 이전 학기에는 명단이 없다. 가장 가까운 명단이라도 써야 출석부가 비지 않는다.
    @Test
    void 명단이_없는_더_옛날_학기는_가장_가까운_명단을_쓴다() {
        meetingRepository.save(
            Meeting.builder().meetingDate(LocalDate.of(2026, 4, 1)).semester(AdmissionSemester.Y26_1).build());
        transition();

        assertThat(attendanceService.getMembersWithPresence("2026-04-01", null))
            .extracting(row -> row.get("name")).containsExactly("사용자0002");
    }

    @Test
    void 지난_학기_지원자의_연락처와_지원서는_LEAD_이상과_HR팀만_본다() {
        RecruitMember old = recruitMemberRepository.save(application("0001", OLD, true));
        RecruitMember current = recruitMemberRepository.save(application("0003", NEW, false));
        transition();

        CustomUserDetails coreUser = signedIn(UserRole.CORE, TeamType.TECH);
        assertThat(phoneNumbers(coreUser)).containsExactlyInAnyOrder(null, "01000000003");
        assertThatThrownBy(() -> recruitMemberController.getSpecifiedMember(coreUser, old.getId()))
            .hasFieldOrPropertyWithValue("errorCode", GlobalErrorCode.FORBIDDEN_USER);
        assertThat(recruitMemberController.getSpecifiedMember(coreUser, current.getId())).isNotNull();

        for (CustomUserDetails allowed : List.of(
            signedIn(UserRole.CORE, TeamType.HR), signedIn(UserRole.LEAD, TeamType.TECH))) {
            assertThat(phoneNumbers(allowed)).containsExactlyInAnyOrder("01000000001", "01000000003");
            assertThat(recruitMemberController.getSpecifiedMember(allowed, old.getId())).isNotNull();
        }
    }

    @Test
    void 지난_학기에_지원했거나_신청한_사람도_새_학기_알림을_신청할_수_있다() {
        recruitMemberRepository.save(application("0001", OLD, true));
        RecruitMemberAlertRequest request = alertRequest("010-0000-0001");
        transition();

        alertService.request(request);

        assertThat(alertRepository.findAll())
            .filteredOn(alert -> alert.getPhoneNumber().equals("01000000001"))
            .singleElement()
            .satisfies(alert -> assertThat(alert.getSemester().isBefore(NEW)).isFalse());
        assertThatThrownBy(() -> alertService.request(request))
            .hasFieldOrProperty("errorCode");
    }

    private void transition() {
        transitionService.transition(new SemesterTransitionRequest(OLD, NEW, List.of(), List.of()), core.getId());
    }

    private List<ClubSummaryResponse> search(Long termId, boolean staff) {
        return clubService.search(null, null, null, termId, null, staff, PAGE).getContent();
    }

    private List<String> phoneNumbers(CustomUserDetails me) {
        return recruitMemberController.getMembers(me, null, null, 0, 20, "createdAt", "DESC")
            .getBody().data().stream().map(row -> row.phoneNumber()).toList();
    }

    private static CustomUserDetails signedIn(UserRole role, TeamType team) {
        signIn(100L, role, team);
        return (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    private static ClubPostRequest post() {
        return new ClubPostRequest(ClubPostCategory.values()[0], "글", null);
    }

    private static ClubUpdateRequest emptyUpdate() {
        return new ClubUpdateRequest(null, null, null, null, null, null, null, null, null, null, null);
    }

    private static RecruitMemberAlertRequest alertRequest(String phoneNumber) {
        RecruitMemberAlertRequest request = new RecruitMemberAlertRequest();
        request.setName("홍길동");
        request.setPhoneNumber(phoneNumber);
        request.setEmail("hong@inha.edu");
        request.setPrivacyAgreement(true);
        request.setAlertAgreement(true);
        request.setAlertType(RecruitMemberAlertType.RECRUITMENT_OPEN);
        return request;
    }

    private static void assertNotFound(Runnable call) {
        assertError(call, ClubErrorCode.CLUB_NOT_FOUND);
    }

    private static void assertTermClosed(Runnable call) {
        assertError(call, ClubErrorCode.TERM_CLOSED);
    }

    private static void assertSemesterClosed(Runnable call) {
        assertError(call, SemesterErrorCode.SEMESTER_CLOSED);
    }

    private static void assertError(Runnable call, ErrorCode code) {
        assertThatThrownBy(call::run).hasFieldOrPropertyWithValue("errorCode", code);
    }
}
