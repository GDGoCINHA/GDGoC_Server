package inha.gdgoc.domain.admin.recruit.core.service;

import static inha.gdgoc.domain.semester.SemesterFixtures.coreApplication;
import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.fasterxml.jackson.databind.ObjectMapper;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreApplicationAcceptRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreApplicationRejectRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreInterviewStartRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreInterviewUpdateRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreReviewNoteCreateRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreReviewNoteUpdateRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.request.RecruitCoreVoteRequest;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreInterviewerCandidateResponse;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse.Interviewer;
import inha.gdgoc.domain.admin.recruit.core.dto.response.RecruitCoreReviewResponse.Note;
import inha.gdgoc.domain.admin.recruit.core.exception.RecruitCoreReviewErrorCode;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreMyApplicationResponse;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreReviewNoteKind;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreVote;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.core.service.RecruitCoreApplicationService;
import inha.gdgoc.domain.resource.service.S3Service;
import inha.gdgoc.domain.semester.exception.SemesterErrorCode;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import inha.gdgoc.domain.semester.SemesterFixtures;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.audit.AuditDetails;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

/** 서류 → 면접 → 최종 결정. 누가 투표할 수 있고 언제 합격할 수 있는지, 지원자에게 무엇이 나가지 않는지를 지킨다. */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class RecruitCoreReviewServiceTest {

    private static final Instant INTERVIEW_AT = Instant.parse("2027-01-10T09:00:00Z");

    @Autowired
    private RecruitCoreReviewService reviewService;

    @Autowired
    private RecruitCoreAdminService adminService;

    @Autowired
    private RecruitCoreApplicationService applicationService;

    @Autowired
    private CurrentSemesterService currentSemesterService;

    @Autowired
    private RecruitCoreApplicationRepository applicationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private S3Service s3Service;

    private User applicant;
    private Long leadA;
    private Long leadB;
    private Long leadC;
    private Long organizer;
    private Long id;

    @BeforeEach
    void setUp() {
        applicant = userRepository.save(user("9100", UserRole.GUEST, null));
        leadA = userRepository.save(user("9101", UserRole.LEAD, TeamType.TECH)).getId();
        leadB = userRepository.save(user("9102", UserRole.LEAD, TeamType.HR)).getId();
        leadC = userRepository.save(user("9103", UserRole.LEAD, TeamType.BD)).getId();
        organizer = userRepository.save(user("9104", UserRole.ORGANIZER, null)).getId();
        id = apply(applicant, currentSemesterService.current().label());
    }

    @Test
    void 서류를_의논하고_한_명이_면접으로_넘긴다() {
        comment(leadA, RecruitCoreReviewNoteKind.DOCUMENT_COMMENT, "포트폴리오가 좋습니다");
        comment(leadB, RecruitCoreReviewNoteKind.DOCUMENT_COMMENT, "동의합니다");

        RecruitCoreReviewResponse review = start(leadA);

        assertThat(review.resultStatus()).isEqualTo(RecruitCoreResultStatus.INTERVIEW);
        assertThat(review.document().byName()).isEqualTo("사용자9101");
        assertThat(review.document().note()).isEqualTo("서류 통과");
        assertThat(review.result()).isNull();
        assertThat(review.notes()).extracting(Note::authorName, Note::mine)
            .containsExactly(tuple("사용자9101", true), tuple("사용자9102", false));
        assertFails(RecruitCoreReviewErrorCode.ALREADY_INTERVIEWING, () -> start(leadB));
    }

    @Test
    void 면접으로_넘기기_전에는_면접을_기록하거나_합격시킬_수_없다() {
        assertFails(RecruitCoreReviewErrorCode.NOT_INTERVIEWING, () -> schedule(leadA, leadB));
        assertFails(RecruitCoreReviewErrorCode.NOT_INTERVIEWING, () -> vote(leadA, RecruitCoreVote.APPROVE));
        assertFails(RecruitCoreReviewErrorCode.NOT_INTERVIEWING,
            () -> comment(leadA, RecruitCoreReviewNoteKind.INTERVIEW_COMMENT, "면접"));
        assertFails(RecruitCoreReviewErrorCode.NOT_INTERVIEWING, () -> accept(leadA));
    }

    @Test
    void 탈퇴한_지원자는_합격시킬_수_없다() {
        start(leadA);
        schedule(leadA, leadB);
        vote(leadA, RecruitCoreVote.APPROVE);
        vote(leadB, RecruitCoreVote.APPROVE);
        userRepository.findById(applicant.getId()).orElseThrow().withdraw(INTERVIEW_AT);
        flushAndClear();

        assertFails(RecruitCoreReviewErrorCode.APPLICANT_WITHDRAWN, () -> accept(organizer));

        assertThat(userRepository.findById(applicant.getId()).orElseThrow().getUserRole()).isEqualTo(UserRole.GUEST);
    }

    @Test
    void 면접관_두_명이_동의하면_한_명이_합격을_확정한다() {
        start(leadA);
        schedule(leadA, leadB, leadC);

        vote(leadA, RecruitCoreVote.APPROVE);
        RecruitCoreReviewResponse one = vote(leadB, RecruitCoreVote.REJECT);
        assertThat(one.permissions().canAccept()).isFalse();
        assertFails(RecruitCoreReviewErrorCode.NOT_ENOUGH_APPROVALS, () -> accept(organizer));

        RecruitCoreReviewResponse two = vote(leadC, RecruitCoreVote.APPROVE);
        assertThat(two.approvals()).isEqualTo(2);
        // 동의가 모여도 저절로 합격하지 않는다.
        assertThat(two.resultStatus()).isEqualTo(RecruitCoreResultStatus.INTERVIEW);
        assertThat(two.permissions().canAccept()).isTrue();
        assertThat(two.permissions().canReject()).isFalse();
        assertFails(RecruitCoreReviewErrorCode.ENOUGH_APPROVALS, () -> reject(leadB));

        accept(organizer);
        assertThat(AuditDetails.current()).contains("역할: GUEST → CORE", "결과: INTERVIEW → ACCEPTED");
        RecruitCoreReviewResponse done = reviewService.getReview(id, leadA);
        assertThat(done.resultStatus()).isEqualTo(RecruitCoreResultStatus.ACCEPTED);
        assertThat(done.result().byName()).isEqualTo("사용자9104");
        assertThat(applicant.getUserRole()).isEqualTo(UserRole.CORE);
    }

    @Test
    void 면접관이_두_명이면_다른_운영진_한_명만_마지막_자리를_채운다() {
        start(leadA);
        schedule(leadA);
        assertFails(RecruitCoreReviewErrorCode.NOT_INTERVIEWER, () -> vote(organizer, RecruitCoreVote.APPROVE));

        schedule(leadA, leadB);
        assertThat(reviewService.getReview(id, organizer).permissions().canVote()).isTrue();
        RecruitCoreReviewResponse filled = vote(organizer, RecruitCoreVote.APPROVE);
        assertThat(filled.interviewers()).extracting(Interviewer::userId, Interviewer::substitute)
            .containsExactlyInAnyOrder(tuple(leadA, false), tuple(leadB, false), tuple(organizer, true));

        assertThat(reviewService.getReview(id, leadC).permissions().canVote()).isFalse();
        assertFails(RecruitCoreReviewErrorCode.NOT_INTERVIEWER, () -> vote(leadC, RecruitCoreVote.APPROVE));

        // 투표를 거두면 자리가 다시 비어 다른 사람이 채울 수 있다.
        assertThat(reviewService.cancelVote(id, organizer).interviewers()).hasSize(2);
        assertThat(vote(leadC, RecruitCoreVote.REJECT).interviewers()).hasSize(3);
    }

    @Test
    void 투표는_고치고_거둘_수_있지만_투표한_면접관은_뺄_수_없다() {
        start(leadA);
        schedule(leadA, leadB);
        vote(leadA, RecruitCoreVote.REJECT);
        assertThat(vote(leadA, RecruitCoreVote.APPROVE).approvals()).isEqualTo(1);

        assertFails(RecruitCoreReviewErrorCode.INTERVIEWER_VOTED, () -> schedule(leadB, leadC));
        assertThat(schedule(leadA, leadC).approvals()).isEqualTo(1);

        assertThat(reviewService.cancelVote(id, leadA).approvals()).isZero();
        assertThat(schedule(leadB, leadC).interviewers()).extracting(Interviewer::userId)
            .containsExactlyInAnyOrder(leadB, leadC);
    }

    @Test
    void 면접관은_지원자를_뺀_LEAD_이상에서만_고른다() {
        Long core = userRepository.save(user("9105", UserRole.CORE, TeamType.HR)).getId();
        Long admin = userRepository.save(SemesterFixtures.admin("9106", UserRole.MEMBER, null)).getId();
        applicant.changeRole(UserRole.LEAD);
        start(leadA);

        assertThat(reviewService.getCandidates(id, leadA)).extracting(RecruitCoreInterviewerCandidateResponse::userId)
            .contains(leadA, leadB, organizer, admin).doesNotContain(core, applicant.getId());
        for (Long invalid : List.of(core, applicant.getId(), -1L)) {
            assertFails(RecruitCoreReviewErrorCode.INVALID_INTERVIEWER, () -> schedule(leadA, invalid));
        }
    }

    @Test
    void 면접_질문과_답변을_기록하고_작성한_사람만_고친다() {
        start(leadA);
        reviewService.addNote(id, leadA, new RecruitCoreReviewNoteCreateRequest(
            RecruitCoreReviewNoteKind.INTERVIEW_QNA, " 협업 경험은? ", "동아리에서 백엔드를 맡았습니다"));
        comment(leadB, RecruitCoreReviewNoteKind.INTERVIEW_COMMENT, "차분합니다");
        List<Note> notes = reviewService.getReview(id, leadA).notes();
        Long qna = notes.get(0).id();
        assertThat(notes.get(0).question()).isEqualTo("협업 경험은?");

        RecruitCoreReviewNoteUpdateRequest change = new RecruitCoreReviewNoteUpdateRequest("협업 경험은?", "고친 답변");
        assertFails(RecruitCoreReviewErrorCode.NOT_AUTHOR, () -> reviewService.updateNote(id, qna, leadB, change));
        assertFails(RecruitCoreReviewErrorCode.NOT_AUTHOR, () -> reviewService.deleteNote(id, qna, leadB));
        assertThat(reviewService.updateNote(id, qna, leadA, change).notes().get(0).content()).isEqualTo("고친 답변");
        assertThat(reviewService.deleteNote(id, qna, leadA).notes()).hasSize(1);

        assertFails(RecruitCoreReviewErrorCode.INVALID_QUESTION,
            () -> comment(leadA, RecruitCoreReviewNoteKind.INTERVIEW_QNA, "질문 없는 답변"));
        Long other = apply(userRepository.save(user("9106", UserRole.GUEST, null)),
            currentSemesterService.current().label());
        Long comment = notes.get(1).id();
        assertThatThrownBy(() -> reviewService.deleteNote(other, comment, leadB)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 결과가_정해지면_모든_기록이_잠긴다() {
        comment(leadA, RecruitCoreReviewNoteKind.DOCUMENT_COMMENT, "댓글");
        reject(leadB);

        RecruitCoreReviewResponse review = reviewService.getReview(id, leadA);
        // 서류를 통과한 적이 없으면 서류 불합격이다.
        assertThat(review.document()).isNull();
        assertThat(review.result().note()).isEqualTo("불합격 메모");
        assertThat(review.permissions().canEdit()).isFalse();
        assertThat(review.permissions().canReject()).isFalse();
        Long note = review.notes().get(0).id();
        for (ThrowingCallable write : List.<ThrowingCallable>of(
            () -> start(leadA),
            () -> schedule(leadA),
            () -> vote(leadA, RecruitCoreVote.APPROVE),
            () -> comment(leadA, RecruitCoreReviewNoteKind.DOCUMENT_COMMENT, "늦은 댓글"),
            () -> reviewService.deleteNote(id, note, leadA),
            () -> accept(leadA))) {
            assertFails(RecruitCoreReviewErrorCode.ALREADY_DECIDED, write);
        }
    }

    @Test
    void 지난_학기_지원서는_읽기만_한다() {
        Long old = apply(userRepository.save(user("9107", UserRole.GUEST, null)), "2025-2");

        assertThat(reviewService.getReview(old, leadA).permissions().canEdit()).isFalse();
        assertFails(SemesterErrorCode.SEMESTER_CLOSED,
            () -> reviewService.startInterview(old, leadA, new RecruitCoreInterviewStartRequest("통과")));
    }

    @Test
    void LEAD_이상도_본인_지원서는_심사_화면에서_볼_수_없다() {
        applicant.changeRole(UserRole.ORGANIZER);
        Long me = applicant.getId();

        for (ThrowingCallable access : List.<ThrowingCallable>of(
            () -> reviewService.getReview(id, me),
            () -> reviewService.getCandidates(id, me),
            () -> adminService.getApplicationDetail(id, me),
            () -> start(me),
            () -> comment(me, RecruitCoreReviewNoteKind.DOCUMENT_COMMENT, "내 지원서"),
            () -> reject(me))) {
            assertFails(RecruitCoreReviewErrorCode.OWN_APPLICATION, access);
        }
        reject(leadA);
        assertThat(applicationService.getApplicantDetailForViewer(id, me, UserRole.ORGANIZER).review()).isNull();
        assertThat(applicationService.getApplicantDetailForViewer(id, leadA, UserRole.LEAD).review()).isNotNull();
    }

    @Test
    void 지원자에게는_면접_일시와_장소만_나가고_심사_기록은_나가지_않는다() throws Exception {
        comment(leadA, RecruitCoreReviewNoteKind.DOCUMENT_COMMENT, "비밀댓글");
        start(leadA);
        schedule(leadA, leadB);
        reviewService.vote(id, leadA, new RecruitCoreVoteRequest(RecruitCoreVote.APPROVE, "비밀투표"));
        flushAndClear();

        RecruitCoreApplication application = applicationRepository.findById(id).orElseThrow();
        RecruitCoreMyApplicationResponse mine = RecruitCoreMyApplicationResponse.from(application);
        assertThat(mine.documentPassed()).isTrue();
        assertThat(mine.interviewAt()).isEqualTo(INTERVIEW_AT);
        assertThat(mine.interviewLocation()).isEqualTo("하이테크 101호");

        String visible = objectMapper.writeValueAsString(List.of(mine,
            applicationService.getApplicantDetailForViewer(id, applicant.getId(), UserRole.GUEST)));
        assertThat(visible).doesNotContain("비밀댓글", "비밀투표", "서류 통과", "사용자9101", "사용자9102");
    }

    private Long apply(User user, String session) {
        return applicationRepository.save(
            coreApplication(user, session, RecruitCoreResultStatus.SUBMITTED)).getId();
    }

    private RecruitCoreReviewResponse start(Long me) {
        return reviewService.startInterview(id, me, new RecruitCoreInterviewStartRequest("서류 통과"));
    }

    private RecruitCoreReviewResponse schedule(Long... interviewers) {
        RecruitCoreReviewResponse response = reviewService.updateInterview(id, leadA,
            new RecruitCoreInterviewUpdateRequest(INTERVIEW_AT, " 하이테크 101호 ", " ", Set.of(interviewers)));
        flushAndClear();
        return response;
    }

    private RecruitCoreReviewResponse vote(Long me, RecruitCoreVote vote) {
        return reviewService.vote(id, me, new RecruitCoreVoteRequest(vote, "이유"));
    }

    private void comment(Long me, RecruitCoreReviewNoteKind kind, String content) {
        reviewService.addNote(id, me, new RecruitCoreReviewNoteCreateRequest(kind, null, content));
    }

    private void accept(Long me) {
        adminService.accept(id, me, new RecruitCoreApplicationAcceptRequest("합격 메모", true));
        applicant = userRepository.findById(applicant.getId()).orElseThrow();
    }

    private void reject(Long me) {
        adminService.reject(id, me, new RecruitCoreApplicationRejectRequest("불합격 메모"));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private static void assertFails(ErrorCode code, ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class,
            ex -> assertThat(ex.getErrorCode()).isEqualTo(code));
    }
}
