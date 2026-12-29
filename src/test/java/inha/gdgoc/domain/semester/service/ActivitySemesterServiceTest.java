package inha.gdgoc.domain.semester.service;

import static inha.gdgoc.domain.recruit.member.enums.AdmissionSemester.Y25_2;
import static inha.gdgoc.domain.recruit.member.enums.AdmissionSemester.Y26_1;
import static inha.gdgoc.domain.recruit.member.enums.AdmissionSemester.Y26_2;
import static inha.gdgoc.domain.recruit.member.enums.AdmissionSemester.Y27_1;
import static inha.gdgoc.domain.semester.SemesterFixtures.application;
import static inha.gdgoc.domain.semester.SemesterFixtures.coreApplication;
import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import inha.gdgoc.domain.club.club.entity.Club;
import inha.gdgoc.domain.club.club.entity.ClubTerm;
import inha.gdgoc.domain.club.club.enums.ClubCategory;
import inha.gdgoc.domain.club.club.repository.ClubRepository;
import inha.gdgoc.domain.club.club.repository.ClubTermRepository;
import inha.gdgoc.domain.club.completion.dto.response.CompletedClubResponse;
import inha.gdgoc.domain.club.completion.entity.ClubCompletion;
import inha.gdgoc.domain.club.completion.enums.ClubCompletionStatus;
import inha.gdgoc.domain.club.completion.repository.ClubCompletionRepository;
import inha.gdgoc.domain.club.member.entity.ClubMember;
import inha.gdgoc.domain.club.member.repository.ClubMemberRepository;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.member.dto.response.RecruitMemberSummaryResponse;
import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.recruit.member.service.RecruitMemberService;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest;
import inha.gdgoc.domain.semester.dto.response.ActivitySemesterResponse;
import inha.gdgoc.domain.semester.dto.response.CurrentSemesterResponse;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.user.dto.response.UserProfileResponse;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.domain.user.service.UserProfileService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** 프로필의 활동 학기와 지원자 목록의 기존 부원 표시를 실제 전환까지 거쳐 검증한다. */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class ActivitySemesterServiceTest {

    @Autowired private UserProfileService userProfileService;
    @Autowired private RecruitMemberService recruitMemberService;
    @Autowired private SemesterTransitionService transitionService;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RecruitMemberRepository recruitMemberRepository;
    @Autowired private RecruitCoreApplicationRepository coreApplicationRepository;
    @Autowired private ClubTermRepository clubTermRepository;
    @Autowired private ClubRepository clubRepository;
    @Autowired private ClubMemberRepository clubMemberRepository;
    @Autowired private ClubCompletionRepository clubCompletionRepository;

    private Long actorId;

    @BeforeEach
    void setUp() {
        recruitMemberRepository.deleteAll();
        actorId = save("0000", UserRole.GUEST, null).getId();
        semesterRepository.save(Semester.start(Y26_2, Instant.parse("2026-08-01T00:00:00Z")));
    }

    @Test
    void 전환해도_지난_학기는_그때의_역할과_팀으로_남는다() {
        User core = save("0001", UserRole.CORE, TeamType.TECH);

        transition();

        assertThat(profile(core).activitySemesters())
            .containsExactly(ActivitySemesterResponse.of(Y26_2, UserRole.CORE, TeamType.TECH));
    }

    @Test
    void 명단이_없는_학기는_납부한_지원서와_합격한_운영진_지원서로_보여_준다() {
        User member = save("0001", UserRole.MEMBER, null);
        apply("0001", true, Y25_2);
        apply("0001", true, Y26_1);
        saveCore(member, "2026-1", RecruitCoreResultStatus.ACCEPTED);
        saveCore(member, "2025-1", RecruitCoreResultStatus.REJECTED);

        assertThat(profile(member).activitySemesters()).containsExactly(
            ActivitySemesterResponse.of(Y26_2, UserRole.MEMBER, null),
            ActivitySemesterResponse.of(Y26_1, UserRole.CORE, TeamType.TECH),
            ActivitySemesterResponse.of(Y25_2, UserRole.MEMBER, null));
    }

    @Test
    void 회비를_내지_않은_지원과_GUEST_는_활동으로_보지_않는다() {
        User guest = save("0001", UserRole.GUEST, null);
        apply("0001", false, Y26_1);

        assertThat(profile(guest).activitySemesters()).isEmpty();
    }

    @Test
    void 명단이_있는_학기는_지원서가_달라도_명단만_따른다() {
        User guest = save("0001", UserRole.GUEST, null);
        save("0002", UserRole.MEMBER, null);
        transition();
        // 전환이 끝난 뒤 지난 학기 회차로 합격 지원서가 있어도 그 학기 활동이 되지 않는다.
        saveCore(guest, "2026-2", RecruitCoreResultStatus.ACCEPTED);

        assertThat(profile(guest).activitySemesters()).isEmpty();
    }

    @Test
    void 새_학기에_미리_합격한_사람의_이번_학기는_합격_전_역할이다() {
        User member = save("0001", UserRole.CORE, TeamType.TECH);
        User newcomer = save("0002", UserRole.CORE, TeamType.TECH);
        saveCore(member, "2027-1", RecruitCoreResultStatus.ACCEPTED)
            .recordApplicantBefore(UserRole.MEMBER, null);
        saveCore(newcomer, "2027-1", RecruitCoreResultStatus.ACCEPTED)
            .recordApplicantBefore(UserRole.GUEST, null);

        assertThat(profile(member).activitySemesters())
            .containsExactly(ActivitySemesterResponse.of(Y26_2, UserRole.MEMBER, null));
        assertThat(profile(newcomer).activitySemesters()).isEmpty();

        transition();

        assertThat(profile(member).activitySemesters()).containsExactly(
            ActivitySemesterResponse.of(Y27_1, UserRole.CORE, TeamType.TECH),
            ActivitySemesterResponse.of(Y26_2, UserRole.MEMBER, null));
    }

    @Test
    void 회비만_낸_사람이_나중에_가입하면_이메일로_지난_학기를_찾는다() {
        apply("0001", true, Y26_2);
        transition();

        User late = save("0001", UserRole.GUEST, null);

        assertThat(profile(late).activitySemesters())
            .containsExactly(ActivitySemesterResponse.of(Y26_2, UserRole.MEMBER, null));
    }

    @Test
    void 지난_학기_부원에게만_지원하기_전까지_재지원을_안내한다() {
        User member = save("0001", UserRole.MEMBER, null);
        User guest = save("0002", UserRole.GUEST, null);
        User organizer = save("0003", UserRole.ORGANIZER, TeamType.HQ);
        assertThat(profile(member).reapplySemester()).isNull();

        transition();

        assertThat(profile(member).reapplySemester()).isEqualTo(CurrentSemesterResponse.from(Y27_1));
        assertThat(profile(guest).reapplySemester()).isNull();
        assertThat(profile(organizer).reapplySemester()).isNull();

        apply("0001", false, Y27_1);
        assertThat(profile(member).reapplySemester()).isNull();
    }

    @Test
    void 지원자_목록에_앞서_활동한_학기만_보여_준다() {
        save("0001", UserRole.MEMBER, null);
        apply("0001", true, Y26_1);
        transition();
        apply("0001", false, Y27_1);
        apply("0002", false, Y27_1);

        assertThat(applicants())
            .extracting(RecruitMemberSummaryResponse::studentId,
                RecruitMemberSummaryResponse::admissionSemester,
                row -> row.previousSemesters().stream().map(CurrentSemesterResponse::label).toList())
            .containsExactlyInAnyOrder(
                tuple("12200001", Y27_1, List.of("2026-2", "2026-1")),
                tuple("12200001", Y26_1, List.of()),
                tuple("12200002", Y27_1, List.of()));
    }

    @Test
    void 학번만_같고_이름과_이메일이_다르면_기존_부원이_아니다() {
        save("0001", UserRole.MEMBER, null);
        transition();
        RecruitMember other = application("0009", Y27_1, false);
        recruitMemberRepository.save(RecruitMember.builder()
            .name("다른사람").studentId("12200001").email(other.getEmail())
            .enrolledClassification(other.getEnrolledClassification()).phoneNumber(other.getPhoneNumber())
            .gender(other.getGender()).birth(other.getBirth()).major(other.getMajor())
            .isPayed(false).admissionSemester(Y27_1).build());

        assertThat(applicants()).singleElement()
            .satisfies(row -> assertThat(row.previousSemesters()).isEmpty());
    }

    @Test
    void 끝까지_남아_완주한_소모임만_이름으로_보여_준다() {
        User member = save("0001", UserRole.MEMBER, null);
        ClubTerm term = clubTermRepository.save(ClubTerm.create("2026-2학기", new BigDecimal("0.50")));
        club(term, member, "완주", ClubCompletionStatus.COMPLETED, false);
        club(term, member, "실패", ClubCompletionStatus.FAILED, false);
        club(term, member, "탈퇴", ClubCompletionStatus.COMPLETED, true);

        transition();

        assertThat(profile(member).completedClubs())
            .containsExactly(new CompletedClubResponse("완주", "2026-2학기"));
    }

    private void club(ClubTerm term, User member, String name, ClubCompletionStatus status, boolean left) {
        User leader = save("9" + name.hashCode() % 1000, UserRole.ORGANIZER, null);
        Club club = clubRepository.save(Club.create(
            term, leader, name, ClubCategory.ETC, "요약", null, null, null, null, null, null, null));
        ClubMember row = ClubMember.founder(club, member, Instant.now());
        if (left) {
            row.leave(Instant.now());
        }
        clubMemberRepository.save(row);
        ClubCompletion completion = ClubCompletion.create(club);
        completion.confirm(status, null, leader.getId(), Instant.now());
        clubCompletionRepository.save(completion);
    }

    private void transition() {
        transitionService.transition(new SemesterTransitionRequest(Y26_2, Y27_1, List.of(), List.of()), actorId);
    }

    private UserProfileResponse profile(User user) {
        return userProfileService.getMyProfile(user.getId());
    }

    private List<RecruitMemberSummaryResponse> applicants() {
        return recruitMemberService.searchSummaries(null, null, PageRequest.of(0, 20), true).getContent();
    }

    private User save(String key, UserRole role, TeamType team) {
        return userRepository.save(user(key, role, team));
    }

    private void apply(String key, boolean payed, AdmissionSemester semester) {
        recruitMemberRepository.save(application(key, semester, payed));
    }

    private RecruitCoreApplication saveCore(User user, String session, RecruitCoreResultStatus status) {
        return coreApplicationRepository.save(coreApplication(user, session, status));
    }
}
