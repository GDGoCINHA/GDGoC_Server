package inha.gdgoc.domain.recruit.form.service;

import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.choice;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.file;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.form;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.grid;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.interview;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.plain;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.scale;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.teamForm;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.text;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.withOther;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import inha.gdgoc.domain.recruit.common.dto.RecruitScheduleNotice;
import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.recruit.common.service.RecruitPeriodService;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormAnswer;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import inha.gdgoc.domain.recruit.form.dto.RecruitTeamFormPayload;
import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;
import inha.gdgoc.domain.recruit.form.exception.RecruitFormErrorCode;
import inha.gdgoc.domain.resource.enums.S3KeyType;
import inha.gdgoc.domain.resource.exception.ResourceException;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.global.exception.BusinessException;
import jakarta.validation.Validator;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** 양식 저장 규칙과 답변 검사. 지원자가 본 질문과 저장되는 답변이 어긋나지 않는지를 본다. */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class RecruitDocumentServiceTest {

    private static final Long APPLICANT = 1L;

    @Autowired
    private RecruitDocumentService service;

    @Autowired
    private Validator validator;

    @Autowired
    private RecruitPeriodService periodService;

    // 기본 문서가 검증을 통과하지 못하면 운영진이 한 글자도 고치지 않고 저장해도 거절된다.
    @Test
    void 기본_문서는_그대로_저장할_수_있다() {
        for (RecruitType type : RecruitType.values()) {
            RecruitFormPayload content = service.getForm(type).content();
            assertThat(validator.validate(content)).isEmpty();
            assertThat(service.saveForm(type, 0, content, null).revision()).isEqualTo(1);
            assertThat(service.getForm(type).content()).isEqualTo(content);
        }
        assertThat(validator.validate(service.getGuide().content())).isEmpty();
        assertThat(service.saveGuide(0, service.getGuide().content(), null).revision()).isEqualTo(1);
    }

    @Test
    void 다른_사람이_먼저_저장했으면_거절한다() {
        service.saveForm(RecruitType.CORE, 0, form(text("a", "먼저", true, 10)), null);

        assertFails(RecruitFormErrorCode.DOCUMENT_CONFLICT,
            () -> service.saveForm(RecruitType.CORE, 0, form(text("a", "나중", true, 10)), null));
        assertThat(service.getForm(RecruitType.CORE).content().questions().get(0).label()).isEqualTo("먼저");
        assertThat(service.saveForm(RecruitType.CORE, 1, form(text("a", "다음", true, 10)), null).revision())
            .isEqualTo(2);
    }

    @Test
    void 유형과_설정이_맞지_않는_양식은_저장할_수_없다() {
        RecruitFormQuestion valid = text("a", "질문", true, 10);
        List<RecruitFormPayload> broken = List.of(
            form(valid, valid),
            form(plain("a", RecruitQuestionType.SHORT_TEXT, true)),
            form(plain("a", RecruitQuestionType.DROPDOWN, true)),
            form(choice("a", RecruitQuestionType.DATE, null, "가")),
            form(choice("a", RecruitQuestionType.MULTI_CHOICE, null, "가", "가")),
            form(choice("a", RecruitQuestionType.MULTI_CHOICE, 3, "가", "나")),
            form(choice("a", RecruitQuestionType.SINGLE_CHOICE, 1, "가", "나")));

        for (RecruitFormPayload content : broken) {
            assertFails(RecruitFormErrorCode.FORM_INVALID, () -> service.saveForm(RecruitType.CORE, 0, content, null));
        }
        assertThat(service.getForm(RecruitType.CORE).revision()).isZero();
    }

    @Test
    void 팀_질문은_팀마다_따로_저장한다() {
        assertThat(service.getTeamForms()).hasSize(TeamType.values().length)
            .allSatisfy(form -> assertThat(form.content().questions()).isEmpty());

        service.saveTeamForm(TeamType.TECH, 0, teamForm(text("a", "TECH 질문", true, 10)), null);
        // 다른 팀이나 공통 질문이 먼저 저장됐어도 부딪히지 않는다.
        service.saveTeamForm(TeamType.BD, 0, teamForm(text("a", "BD 질문", true, 10)), null);
        service.saveForm(RecruitType.CORE, 0, form(text("a", "공통", true, 10)), null);

        assertFails(RecruitFormErrorCode.DOCUMENT_CONFLICT,
            () -> service.saveTeamForm(TeamType.TECH, 0, teamForm(), null));
        assertThat(service.getTeamForms())
            .filteredOn(form -> form.revision() > 0)
            .extracting(form -> form.team(), form -> form.content().questions().get(0).label())
            .containsExactlyInAnyOrder(tuple(TeamType.TECH, "TECH 질문"), tuple(TeamType.BD, "BD 질문"));
    }

    @Test
    void 팀_질문도_같은_규칙으로_검사하고_면접_일시는_묻지_않는다() {
        RecruitFormQuestion valid = text("a", "질문", true, 10);
        for (RecruitTeamFormPayload broken : List.of(
            teamForm(valid, valid),
            teamForm(plain("a", RecruitQuestionType.DROPDOWN, true)),
            teamForm(interview("when", "10:00", "12:00", 30)))) {
            assertFails(RecruitFormErrorCode.FORM_INVALID, () -> service.saveTeamForm(TeamType.HR, 0, broken, null));
        }
    }

    @Test
    void 답변은_질문과_함께_순서대로_보존한다() {
        saveEveryType();

        assertThat(service.acceptAnswers(RecruitType.CORE, 1, validAnswers(), APPLICANT))
            .containsExactly(
                new RecruitFormAnswer("text", RecruitQuestionType.LONG_TEXT, "자유 질문", null),
                new RecruitFormAnswer("one", RecruitQuestionType.DROPDOWN, "one", "가"),
                new RecruitFormAnswer("many", RecruitQuestionType.MULTI_CHOICE, "many", List.of("가", "나")),
                new RecruitFormAnswer("date", RecruitQuestionType.DATE, "date", "2027-01-05"),
                new RecruitFormAnswer("agree", RecruitQuestionType.AGREEMENT, "agree", true));
    }

    @Test
    void 질문에_맞지_않는_답변은_거절한다() {
        saveEveryType();
        Map<String, Object> wrong = new HashMap<>();
        wrong.put("text", "열한 글자를 넘기는 답변");
        wrong.put("one", "라");
        wrong.put("many", List.of("가", "나", "다"));
        wrong.put("date", "2027-02-30");
        wrong.put("agree", false);

        wrong.forEach((id, value) -> {
            Map<String, Object> answers = validAnswers();
            answers.put(id, value);
            assertFails(RecruitFormErrorCode.ANSWER_INVALID,
                () -> service.acceptAnswers(RecruitType.CORE, 1, answers, APPLICANT));
        });
        for (Object value : List.of(1, "가", List.of("가", "가"), List.of(1), Map.of("a", "b"))) {
            Map<String, Object> answers = validAnswers();
            answers.put("many", value);
            assertFails(RecruitFormErrorCode.ANSWER_INVALID,
                () -> service.acceptAnswers(RecruitType.CORE, 1, answers, APPLICANT));
        }
        Map<String, Object> missing = validAnswers();
        missing.remove("one");
        assertFails(RecruitFormErrorCode.ANSWER_INVALID,
            () -> service.acceptAnswers(RecruitType.CORE, 1, missing, APPLICANT));
    }

    @Test
    void 바뀌기_전_양식으로_쓴_답변은_다시_확인하게_한다() {
        saveEveryType();

        assertFails(RecruitFormErrorCode.FORM_CHANGED,
            () -> service.acceptAnswers(RecruitType.CORE, 0, validAnswers(), APPLICANT));
        Map<String, Object> removed = validAnswers();
        removed.put("motivation", "지운 질문의 답");
        assertFails(RecruitFormErrorCode.FORM_CHANGED,
            () -> service.acceptAnswers(RecruitType.CORE, null, removed, APPLICANT));
    }

    @Test
    void 유형마다_필요한_설정을_본다() {
        List<RecruitFormPayload> broken = List.of(
            form(plain("a", RecruitQuestionType.FILE, true)),
            form(grid("a", RecruitQuestionType.SINGLE_GRID, List.of())),
            form(grid("a", RecruitQuestionType.MULTI_GRID, List.of("행", "행"))),
            form(scale("a", RecruitQuestionType.RATING, 0, 5)),
            form(withOther("a", RecruitQuestionType.DROPDOWN, "가")),
            form(interview("a", "10:00", "10:00", 30)),
            form(interview("a", "10:00", "11:15", 30)),
            form(interview("a", "22:00", "10:00", 30)));

        for (RecruitFormPayload content : broken) {
            assertFails(RecruitFormErrorCode.FORM_INVALID, () -> service.saveForm(RecruitType.CORE, 0, content, null));
        }
        assertFails(RecruitFormErrorCode.FORM_INVALID,
            () -> service.saveForm(RecruitType.MEMBER, 0, form(interview("a", "10:00", "24:00", 30)), null));
        assertThat(validator.validate(form(interview("a", "25:00", "9시", 30)))).hasSize(2);
        assertThat(validator.validate(form(scale("a", RecruitQuestionType.SCALE, 2, 11)))).hasSize(2);
    }

    @Test
    void 기타와_표와_척도와_시각과_링크를_받는다() {
        service.saveForm(RecruitType.CORE, 0, form(
            withOther("other", RecruitQuestionType.MULTI_CHOICE, "가", "나"),
            grid("one", RecruitQuestionType.SINGLE_GRID, List.of("1행", "2행"), "가", "나"),
            grid("many", RecruitQuestionType.MULTI_GRID, List.of("1행", "2행"), "가", "나"),
            scale("scale", RecruitQuestionType.SCALE, 0, 10),
            plain("time", RecruitQuestionType.TIME, true),
            plain("link", RecruitQuestionType.LINK, true)), null);
        Map<String, Object> answers = new HashMap<>(Map.of(
            "other", List.of("가", " 직접 쓴 답 "),
            "one", Map.of("2행", "나", "1행", "가"),
            "many", Map.of("1행", List.of("가", "나"), "2행", List.of("나")),
            "scale", 0,
            "time", "18:30",
            "link", "https://github.com/GDGoCINHA"));

        assertThat(service.acceptAnswers(RecruitType.CORE, 1, answers, APPLICANT))
            .extracting(RecruitFormAnswer::value)
            .containsExactly(
                List.of("가", "직접 쓴 답"),
                List.of(Map.of("row", "1행", "choices", List.of("가")), Map.of("row", "2행", "choices", List.of("나"))),
                List.of(
                    Map.of("row", "1행", "choices", List.of("가", "나")),
                    Map.of("row", "2행", "choices", List.of("나"))),
                0, "18:30", "https://github.com/GDGoCINHA");

        Map<String, List<Object>> wrong = Map.of(
            "other", List.of(List.of("하나", "둘"), List.of(" "), List.of("가".repeat(201))),
            "one", List.of(Map.of("1행", "가"), Map.of("1행", "가", "2행", "다"), Map.of("없는 행", "가"), "가"),
            "many", List.of(Map.of("1행", "가", "2행", List.of("가"))),
            "scale", List.of(11, -1, "5", 1.5),
            "time", List.of("24:10", 18),
            "link", List.of("javascript:alert(1)", "github.com", "https://", "그냥 글"));
        wrong.forEach((id, values) -> values.forEach(value -> {
            Map<String, Object> changed = new HashMap<>(answers);
            changed.put(id, value);
            assertFails(RecruitFormErrorCode.ANSWER_INVALID,
                () -> service.acceptAnswers(RecruitType.CORE, 1, changed, APPLICANT));
        }));
    }

    @Test
    void 파일은_본인이_올린_것만_정한_수까지_받는다() {
        service.saveForm(RecruitType.MEMBER, 0, form(file("file", 2)), null);
        String own = S3KeyType.recruitForm.prefixOf(APPLICANT);

        assertThat(service.acceptAnswers(
                RecruitType.MEMBER, 1, Map.of("file", List.of(own + "a.pdf", own + "b.pdf")), APPLICANT))
            .extracting(RecruitFormAnswer::value).containsExactly(List.of(own + "a.pdf", own + "b.pdf"));
        assertFails(RecruitFormErrorCode.ANSWER_INVALID, () -> service.acceptAnswers(RecruitType.MEMBER, 1,
            Map.of("file", List.of(own + "a", own + "b", own + "c")), APPLICANT));
        for (String key : List.of(S3KeyType.recruitForm.prefixOf(2L) + "a.pdf", S3KeyType.recruitCore.prefixOf(APPLICANT) + "a")) {
            assertThatThrownBy(() -> service.acceptAnswers(
                    RecruitType.MEMBER, 1, Map.of("file", List.of(key)), APPLICANT))
                .isInstanceOf(ResourceException.class);
        }
    }

    @Test
    void 면접_가능_일시는_면접_기간의_시간_칸에서만_고른다() {
        service.saveForm(RecruitType.CORE, 0, form(interview("when", "10:00", "24:00", 30)), null);
        // 기간을 정하기 전에는 고를 수 없으니 필수여도 비워 둔 채 받는다.
        assertThat(service.acceptAnswers(RecruitType.CORE, 1, Map.of(), APPLICANT))
            .extracting(RecruitFormAnswer::value).containsOnlyNulls();

        periodService.save(RecruitType.CORE, Instant.parse("2027-01-01T00:00:00Z"), Instant.parse("2027-01-05T00:00:00Z"),
            new RecruitScheduleNotice(null, Instant.parse("2027-01-09T15:00:00Z"), Instant.parse("2027-01-11T15:00:00Z"),
                null, null, null, null, null), null);

        assertThat(service.acceptAnswers(RecruitType.CORE, 1,
                Map.of("when", List.of("2027-01-12T23:30", "2027-01-10T10:00")), APPLICANT))
            .extracting(RecruitFormAnswer::value).containsExactly(List.of("2027-01-10T10:00", "2027-01-12T23:30"));
        assertFails(RecruitFormErrorCode.ANSWER_INVALID,
            () -> service.acceptAnswers(RecruitType.CORE, 1, Map.of(), APPLICANT));
        assertFails(RecruitFormErrorCode.ANSWER_INVALID,
            () -> service.acceptAnswers(RecruitType.CORE, 1, Map.of("when", List.of("내일")), APPLICANT));
        for (String outside : List.of("2027-01-09T10:00", "2027-01-13T10:00", "2027-01-10T09:30", "2027-01-10T10:10")) {
            assertFails(RecruitFormErrorCode.FORM_CHANGED,
                () -> service.acceptAnswers(RecruitType.CORE, 1, Map.of("when", List.of(outside)), APPLICANT));
        }
        // 이 칸을 그리지 못하는 예전 화면에서 낸 지원서는 막지 않는다.
        assertThat(service.acceptAnswers(RecruitType.CORE, null, Map.of(), APPLICANT)).hasSize(1);
    }

    private void saveEveryType() {
        service.saveForm(RecruitType.CORE, 0, form(
            text("text", "자유 질문", false, 10),
            choice("one", RecruitQuestionType.DROPDOWN, null, "가", "나"),
            choice("many", RecruitQuestionType.MULTI_CHOICE, 2, "가", "나", "다"),
            plain("date", RecruitQuestionType.DATE, true),
            plain("agree", RecruitQuestionType.AGREEMENT, true)), null);
    }

    private static Map<String, Object> validAnswers() {
        return new HashMap<>(Map.of(
            "one", "가", "many", List.of("가", "나"), "date", "2027-01-05", "agree", true));
    }

    private static void assertFails(RecruitFormErrorCode code, ThrowingCallable call) {
        assertThatThrownBy(call)
            .isInstanceOf(BusinessException.class)
            .hasFieldOrPropertyWithValue("errorCode", code);
    }
}
