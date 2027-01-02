package inha.gdgoc.domain.recruit.form.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static inha.gdgoc.domain.semester.SemesterFixtures.application;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.audit.entity.AuditLog;
import inha.gdgoc.domain.audit.repository.AuditLogRepository;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.form.dto.RecruitAnswerFile;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormAnswer;
import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;
import inha.gdgoc.domain.recruit.member.entity.Answer;
import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.enums.InputType;
import inha.gdgoc.domain.recruit.member.enums.SurveyType;
import inha.gdgoc.domain.recruit.member.repository.AnswerRepository;
import inha.gdgoc.domain.recruit.member.repository.RecruitMemberRepository;
import inha.gdgoc.domain.resource.service.S3Service;
import inha.gdgoc.domain.resource.service.S3Service.PrivateFile;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.support.AccessTokens;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 지원서 파일은 그 지원서를 볼 수 있는 사람에게만, 그 지원서에 붙은 것만 나가야 한다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Import(AccessTokens.class)
@Transactional
class RecruitFileDeliveryTest {

    private static final AdmissionSemester NOW = AdmissionSemester.Y26_2;
    private static final AdmissionSemester PAST = AdmissionSemester.Y26_1;
    private static final byte[] CONTENT = "%PDF-지원서".getBytes(StandardCharsets.UTF_8);
    private static final String KEY = "user/1/recruit/core/a.pdf";
    private static final String IMAGE_KEY = "user/1/recruit/core/d.png";
    private static final String ANSWER_KEY = "user/1/recruit/form/b.pdf";
    private static final String PROOF_KEY = "user/1/recruit/member/c.pdf";

    @Autowired private MockMvc mockMvc;
    @Autowired private AccessTokens accounts;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private RecruitCoreApplicationRepository coreRepository;
    @Autowired private RecruitMemberRepository memberRepository;
    @Autowired private AnswerRepository answerRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @MockitoBean private S3Service s3Service;

    @BeforeEach
    void setUp() {
        semesterRepository.save(Semester.start(NOW, Instant.parse("2026-08-01T00:00:00Z")));
        when(s3Service.openPrivateFile(any()))
            .thenAnswer(call -> new PrivateFile(new ByteArrayInputStream(CONTENT), CONTENT.length));
    }

    @Test
    void 본인은_첨부_칸과_파일_질문의_파일을_모두_연다() throws Exception {
        User applicant = accounts.save(UserRole.GUEST);
        Long id = coreApplicationOf(applicant);

        for (String key : List.of(KEY, ANSWER_KEY)) {
            requestCore(accounts.bearer(applicant), id, key)
                .andExpect(status().isOk())
                .andExpect(content().bytes(CONTENT));
            verify(s3Service).openPrivateFile(key);
        }
    }

    /** 지원자가 올린 파일이 우리 주소에서 웹페이지로 실행되거나 공용 PC 에 남으면 안 된다. */
    @Test
    void 파일은_캐시하지_않고_내려받기로만_준다() throws Exception {
        User applicant = accounts.save(UserRole.GUEST);

        requestCore(accounts.bearer(applicant), coreApplicationOf(applicant), KEY)
            .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/octet-stream"))
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment"))
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, CONTENT.length));
    }

    @ParameterizedTest
    @CsvSource({"GUEST, 403", "MEMBER, 403", "CORE, 403", "LEAD, 200", "ORGANIZER, 200", "ADMIN, 200"})
    void 남의_운영진_지원서_파일은_LEAD_이상만_연다(UserRole role, int expected) throws Exception {
        Long id = coreApplicationOf(accounts.save(UserRole.GUEST));

        requestCore(accounts.bearer(role), id, KEY).andExpect(status().is(expected));

        verifyOpened(expected == 200);
    }

    @ParameterizedTest
    @CsvSource({"GUEST, 403", "MEMBER, 403", "CORE, 200", "LEAD, 200"})
    void 이번_학기_부원_지원서_파일은_CORE_이상만_연다(UserRole role, int expected) throws Exception {
        requestMember(accounts.bearer(role), memberApplication("0001", NOW)).andExpect(status().is(expected));

        verifyOpened(expected == 200);
    }

    @ParameterizedTest
    @CsvSource({"CORE, 403", "LEAD, 200"})
    void 지난_학기_부원_지원서_파일은_지원서처럼_막는다(UserRole role, int expected) throws Exception {
        requestMember(accounts.bearer(role), memberApplication("0001", PAST)).andExpect(status().is(expected));

        verifyOpened(expected == 200);
    }

    @Test
    void 부원은_자기_증빙_파일만_연다() throws Exception {
        User applicant = accounts.save(UserRole.GUEST);
        RecruitMember sample = application("0009", NOW, false);
        RecruitMember mine = memberRepository.save(RecruitMember.builder()
            .name(sample.getName()).studentId(sample.getStudentId()).phoneNumber(sample.getPhoneNumber())
            .enrolledClassification(sample.getEnrolledClassification()).gender(sample.getGender())
            .birth(sample.getBirth()).major(sample.getMajor()).isPayed(false).admissionSemester(NOW)
            .email(applicant.getEmail())
            .build());
        attachProof(mine);
        String path = "/api/v1/recruit/member/applications/me/files/" + RecruitAnswerFile.idOf(PROOF_KEY);

        request(path, accounts.bearer(applicant)).andExpect(status().isOk());
        request(path, accounts.bearer(UserRole.GUEST)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @CsvSource({"MEMBER, 403", "CORE, 403", "LEAD, 200"})
    void 작은_그림도_지원서를_볼_수_있는_사람만_받고_기록은_남지_않는다(UserRole role, int expected) throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB), "png", png);
        when(s3Service.openPrivateFile(IMAGE_KEY)).thenReturn(
            new PrivateFile(new ByteArrayInputStream(png.toByteArray()), png.size()));
        Long id = coreApplicationOf(accounts.save(UserRole.GUEST));
        User viewer = accounts.save(role);

        ResultActions result = request(corePath(id, IMAGE_KEY) + "/thumbnail", accounts.bearer(viewer))
            .andExpect(status().is(expected));

        if (expected == 200) {
            result.andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/jpeg"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));
        }
        assertThat(logsOf(viewer)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"CORE, 403", "LEAD, 404"})
    void 지난_학기_부원의_작은_그림도_지원서처럼_막는다(UserRole role, int expected) throws Exception {
        String path = "/api/v1/recruit/member/" + memberApplication("0001", PAST)
            + "/files/" + RecruitAnswerFile.idOf(PROOF_KEY) + "/thumbnail";

        request(path, accounts.bearer(role)).andExpect(status().is(expected));

        // PDF 는 그림이 아니라 S3 까지 가지 않는다.
        verifyOpened(false);
    }

    @Test
    void 로그인하지_않으면_열_수_없다() throws Exception {
        Long id = coreApplicationOf(accounts.save(UserRole.GUEST));
        String fileId = RecruitAnswerFile.idOf(KEY);

        for (String path : List.of(
            "/api/v1/recruit/core/applications/" + id + "/files/" + fileId,
            "/api/v1/recruit/member/1/files/" + fileId,
            "/api/v1/recruit/member/applications/me/files/" + fileId)) {
            mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
            mockMvc.perform(get(path + "/thumbnail")).andExpect(status().isUnauthorized());
        }
        verifyOpened(false);
    }

    /** 주소나 키가 응답에 실리면 화면에 그리지 않아도 개발자 도구로 읽힌다. */
    @Test
    void 지원서_응답에는_저장소_주소와_키가_없다() throws Exception {
        User applicant = accounts.save(UserRole.GUEST);
        Long coreId = coreApplicationOf(applicant);
        Long memberId = memberApplication("0001", NOW);
        String lead = accounts.bearer(UserRole.LEAD);

        for (String path : List.of(
            "/api/v1/recruit/core/applications/" + coreId,
            "/api/v1/admin/recruit/core/applications/" + coreId,
            "/api/v1/recruit/member/" + memberId)) {
            request(path, lead)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(RecruitAnswerFile.idOf(
                    path.contains("member") ? PROOF_KEY : KEY))))
                .andExpect(content().string(not(containsString("amazonaws"))))
                .andExpect(content().string(not(containsString("/recruit/"))));
        }
    }

    @Test
    void 그_지원서에_없는_파일은_열지_않는다() throws Exception {
        Long id = coreApplicationOf(accounts.save(UserRole.GUEST));

        requestCore(accounts.bearer(UserRole.LEAD), id, "user/2/recruit/core/other.pdf")
            .andExpect(status().isNotFound());

        verifyOpened(false);
    }

    @Test
    void 운영진이_연_기록은_남고_본인이_연_기록은_남지_않는다() throws Exception {
        User applicant = accounts.save(UserRole.GUEST);
        User lead = accounts.save(UserRole.LEAD);
        Long id = coreApplicationOf(applicant);

        requestCore(accounts.bearer(applicant), id, KEY);
        requestCore(accounts.bearer(lead), id, KEY);

        assertThat(logsOf(applicant)).isEmpty();
        assertThat(logsOf(lead)).singleElement().satisfies(log -> {
            assertThat(log.getAction()).isEqualTo("운영진 지원서 첨부 파일 열람");
            assertThat(log.getTarget()).contains("applicationId=" + id).doesNotContain(KEY);
        });
    }

    private List<AuditLog> logsOf(User user) {
        return auditLogRepository
            .findAll((log, query, builder) -> builder.equal(log.get("actorUserId"), user.getId()), Pageable.unpaged())
            .getContent();
    }

    private void verifyOpened(boolean opened) {
        if (opened) {
            verify(s3Service).openPrivateFile(anyString());
        } else {
            verify(s3Service, never()).openPrivateFile(anyString());
        }
    }

    private Long coreApplicationOf(User applicant) {
        return coreRepository.save(RecruitCoreApplication.builder()
            .user(applicant).session("2026-2").round(1).name("홍길동").studentId("12200001").phone("010")
            .major("CSE").email("a@inha.edu").team("TECH")
            .motivation("m").wish("w").strengths("s").pledge("p")
            .fileUrls(List.of(KEY, IMAGE_KEY))
            .formAnswers(List.of(new RecruitFormAnswer(
                "file", RecruitQuestionType.FILE, "포트폴리오", List.of(ANSWER_KEY))))
            .resultStatus(RecruitCoreResultStatus.SUBMITTED)
            .build()).getId();
    }

    private Long memberApplication(String key, AdmissionSemester semester) {
        RecruitMember member = memberRepository.save(application(key, semester, false));
        attachProof(member);
        return member.getId();
    }

    private void attachProof(RecruitMember member) {
        answerRepository.save(
            new Answer(member, SurveyType.RECRUIT, InputType.PROOF_FILE, "\"" + PROOF_KEY + "\""));
    }

    private ResultActions requestCore(String token, Long id, String key) throws Exception {
        return request(corePath(id, key), token);
    }

    private static String corePath(Long id, String key) {
        return "/api/v1/recruit/core/applications/" + id + "/files/" + RecruitAnswerFile.idOf(key);
    }

    private ResultActions requestMember(String token, Long id) throws Exception {
        return request("/api/v1/recruit/member/" + id + "/files/" + RecruitAnswerFile.idOf(PROOF_KEY), token);
    }

    private ResultActions request(String path, String token) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, token));
    }
}
