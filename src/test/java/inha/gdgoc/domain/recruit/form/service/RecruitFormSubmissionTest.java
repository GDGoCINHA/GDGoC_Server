package inha.gdgoc.domain.recruit.form.service;

import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.file;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.form;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.teamForm;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.text;
import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.recruit.common.service.RecruitPeriodService;
import inha.gdgoc.domain.recruit.core.dto.request.RecruitCoreApplicationCreateRequest.RecruitCoreApplicationSnapshotRequest;
import inha.gdgoc.domain.recruit.core.dto.request.RecruitCoreApplicationCreateRequest;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.core.service.RecruitCoreApplicationService;
import inha.gdgoc.domain.recruit.form.dto.RecruitAnswerFile;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormAnswer;
import inha.gdgoc.domain.recruit.form.exception.RecruitFormErrorCode;
import inha.gdgoc.domain.recruit.member.service.RecruitMemberService;
import inha.gdgoc.domain.resource.enums.S3KeyType;
import inha.gdgoc.domain.resource.service.S3Service;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.exception.BusinessException;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

/** 양식을 고친 뒤에도 이미 낸 지원서가 낸 그대로 보이는지, 예전 화면과 예전 지원서가 계속 통하는지. */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class RecruitFormSubmissionTest {

    @Autowired
    private RecruitDocumentService documentService;

    @Autowired
    private RecruitCoreApplicationService coreService;

    @Autowired
    private RecruitMemberService memberService;

    @Autowired
    private RecruitCoreApplicationRepository coreRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecruitPeriodService periodService;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private S3Service s3Service;

    private User applicant;

    @BeforeEach
    void setUp() {
        applicant = userRepository.save(user("8888", UserRole.GUEST, null));
        periodService.save(
            RecruitType.CORE,
            Instant.now().minus(1, ChronoUnit.DAYS),
            Instant.now().plus(1, ChronoUnit.DAYS),
            applicant.getId());
    }

    @Test
    void 질문을_바꿔도_이미_낸_운영진_지원서는_그대로다() {
        documentService.saveForm(RecruitType.CORE, 0, form(
            text("motivation", "왜 지원했나요?", true, 100), text("q1", "새 질문", false, 100)), null);
        Long id = submitCore(1, Map.of("motivation", "답변"));
        documentService.saveForm(RecruitType.CORE, 1, form(text("q2", "전부 바꾼 질문", true, 100)), null);
        reload();

        assertThat(coreAnswers(id))
            .extracting(RecruitFormAnswer::label, RecruitFormAnswer::value)
            .containsExactly(
                tuple("왜 지원했나요?", "답변"),
                tuple("새 질문", null));
        assertThat(coreRepository.findById(id).orElseThrow().getMotivation()).isEqualTo("답변");
    }

    @Test
    void 예전_화면이_보낸_운영진_지원서도_같은_모양으로_남는다() {
        Long id = coreService.submit(applicant.getId(), new RecruitCoreApplicationCreateRequest(
            snapshot(), "TECH", "동기", "역할", "강점", "각오", List.of(), null, null, null, null)).applicationId();
        reload();

        // 마지막은 예전 화면에 없던 「면접 가능 일시」다.
        assertThat(coreAnswers(id)).extracting(RecruitFormAnswer::value)
            .containsExactly("동기", "역할", "강점", "각오", null);
    }

    @Test
    void 양식을_고칠_수_있기_전_지원서는_예전_칸에서_읽는다() {
        Long id = coreRepository.save(RecruitCoreApplication.builder()
            .user(applicant).session("2026-2").name("홍길동").studentId("12200001").phone("010")
            .major("컴퓨터공학과").email("a@inha.edu").team("TECH").fileUrls(List.of())
            .motivation("동기").wish("역할").strengths("강점").pledge("각오")
            .resultStatus(RecruitCoreResultStatus.SUBMITTED).build()).getId();
        reload();

        assertThat(coreAnswers(id)).extracting(RecruitFormAnswer::label)
            .containsExactly("지원 동기", "희망 역할 및 수행하고 싶은 업무", "본인의 강점", "각오");
        assertThat(coreAnswers(id)).extracting(RecruitFormAnswer::value)
            .containsExactly("동기", "역할", "강점", "각오");
    }

    @Test
    void 부원_지원서도_낸_질문_그대로_보존하고_증빙은_질문에_섞지_않는다() {
        documentService.saveForm(RecruitType.MEMBER, 0, form(text("q1", "하고 싶은 말", true, 100)), null);
        memberService.addRecruitMember(memberPayload(1, Map.of("q1", "안녕하세요")), null, applicant.getId());
        documentService.saveForm(RecruitType.MEMBER, 1, form(text("q2", "다른 질문", true, 100)), null);
        reload();

        assertThat(memberService.findMyApplication(applicant.getId()).formAnswers())
            .singleElement()
            .satisfies(answer -> {
                assertThat(answer.label()).isEqualTo("하고 싶은 말");
                assertThat(answer.value()).isEqualTo("안녕하세요");
            });
    }

    // 저장된 키가 그대로 나가면 파일이 열리지 않고, 서명 주소를 저장하면 곧 만료된다.
    @Test
    void 파일_답변은_키로_저장하고_볼_때_서명한_주소로_준다() {
        documentService.saveForm(RecruitType.CORE, 0, form(file("file", 1)), null);
        String key = S3KeyType.recruitForm.prefixOf(applicant.getId())
            + "123e4567-e89b-12d3-a456-426614174000-포트폴리오.pdf";
        when(s3Service.getPrivateFileUrl(key)).thenReturn("https://signed");
        Long id = submitCore(1, Map.of("file", List.of(key)));
        reload();

        assertThat(coreRepository.findById(id).orElseThrow().getFormAnswers())
            .extracting(RecruitFormAnswer::value).containsExactly(List.of(key));
        assertThat(coreAnswers(id)).extracting(RecruitFormAnswer::value)
            .containsExactly(List.of(new RecruitAnswerFile(
                RecruitAnswerFile.idOf(key), "포트폴리오.pdf", "https://signed", null)));
    }

    // 두 질문의 id 가 같아도 답이 섞이지 않아야 한다. id 는 공통과 팀에서 따로 만든다.
    @Test
    void 공통_질문_뒤에_희망_팀의_질문을_이어서_보존한다() {
        documentService.saveForm(RecruitType.CORE, 0, form(text("q1", "공통 질문", true, 100)), null);
        documentService.saveTeamForm(TeamType.TECH, 0, teamForm(text("q1", "TECH 질문", true, 100)), null);
        documentService.saveTeamForm(TeamType.BD, 0, teamForm(text("q1", "BD 질문", true, 100)), null);
        Long id = submitTeam("TECH", 1, Map.of("q1", "TECH 답변"));
        documentService.saveTeamForm(TeamType.TECH, 1, teamForm(), null);
        reload();

        assertThat(coreAnswers(id))
            .extracting(RecruitFormAnswer::label, RecruitFormAnswer::value, RecruitFormAnswer::team)
            .containsExactly(
                tuple("공통 질문", "공통 답변", null),
                tuple("TECH 질문", "TECH 답변", TeamType.TECH));
    }

    @Test
    void 팀_질문을_본_그대로_답한_지원서만_받는다() {
        documentService.saveForm(RecruitType.CORE, 0, form(text("q1", "공통 질문", true, 100)), null);
        documentService.saveTeamForm(TeamType.TECH, 0, teamForm(text("t1", "TECH 질문", true, 100)), null);

        // 팀 질문이 생기기 전 화면, 예전 판을 본 화면, 필수 답이 빠진 지원서
        assertSubmitFails(RecruitFormErrorCode.FORM_CHANGED, null, null);
        assertSubmitFails(RecruitFormErrorCode.FORM_CHANGED, 0, Map.of("t1", "답변"));
        assertSubmitFails(RecruitFormErrorCode.FORM_CHANGED, 1, Map.of("removed", "답변"));
        assertSubmitFails(RecruitFormErrorCode.ANSWER_INVALID, 1, Map.of());

        // 질문이 없는 팀이면 예전 화면에서 낸 지원서도 받는다.
        assertThat(submitTeam("BD", null, null)).isNotNull();
    }

    private void assertSubmitFails(RecruitFormErrorCode code, Integer teamRevision, Map<String, Object> answers) {
        assertThatThrownBy(() -> submitTeam("TECH", teamRevision, answers))
            .isInstanceOfSatisfying(BusinessException.class, ex -> assertThat(ex.getErrorCode()).isEqualTo(code));
    }

    @Test
    void 예전_양식을_본_부원_지원서는_받지_않는다() {
        documentService.saveForm(RecruitType.MEMBER, 0, form(text("q1", "하고 싶은 말", true, 100)), null);

        assertThatThrownBy(() -> memberService.addRecruitMember(
                memberPayload(0, Map.of("q1", "안녕하세요")), null, applicant.getId()))
            .isInstanceOf(BusinessException.class);
    }

    private Long submitCore(int revision, Map<String, Object> answers) {
        return coreService.submit(applicant.getId(), new RecruitCoreApplicationCreateRequest(
            snapshot(), "TECH", null, null, null, null, List.of(), revision, answers, 0, Map.of())).applicationId();
    }

    private Long submitTeam(String team, Integer teamRevision, Map<String, Object> teamAnswers) {
        return coreService.submit(applicant.getId(), new RecruitCoreApplicationCreateRequest(
            snapshot(), team, null, null, null, null, List.of(), 1, Map.of("q1", "공통 답변"),
            teamRevision, teamAnswers)).applicationId();
    }

    private List<RecruitFormAnswer> coreAnswers(Long id) {
        return coreService.getApplicantDetailForViewer(id, applicant.getId(), UserRole.GUEST).formAnswers();
    }

    private void reload() {
        entityManager.flush();
        entityManager.clear();
    }

    private static RecruitCoreApplicationSnapshotRequest snapshot() {
        return new RecruitCoreApplicationSnapshotRequest(
            "홍길동", "12200001", "01000000001", "컴퓨터공학과", "a@inha.edu");
    }

    private static Map<String, Object> memberPayload(int revision, Map<String, Object> answers) {
        Map<String, Object> member = new HashMap<>();
        member.put("enrolledClassification", "재학");
        member.put("gender", "남성");
        member.put("birth", "2003.03.01");
        member.put("major", "컴퓨터공학과");
        return new HashMap<>(Map.of("member", member, "formRevision", revision, "answers", answers));
    }
}
