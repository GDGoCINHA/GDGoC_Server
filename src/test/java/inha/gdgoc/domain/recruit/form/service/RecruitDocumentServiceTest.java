package inha.gdgoc.domain.recruit.form.service;

import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.choice;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.form;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.plain;
import static inha.gdgoc.domain.recruit.form.RecruitFormFixtures.text;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormAnswer;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;
import inha.gdgoc.domain.recruit.form.exception.RecruitFormErrorCode;
import inha.gdgoc.global.exception.BusinessException;
import jakarta.validation.Validator;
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

    @Autowired
    private RecruitDocumentService service;

    @Autowired
    private Validator validator;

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
    void 답변은_질문과_함께_순서대로_보존한다() {
        saveEveryType();

        assertThat(service.acceptAnswers(RecruitType.CORE, 1, validAnswers()))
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
                () -> service.acceptAnswers(RecruitType.CORE, 1, answers));
        });
        for (Object value : List.of(1, "가", List.of("가", "가"), List.of(1), Map.of("a", "b"))) {
            Map<String, Object> answers = validAnswers();
            answers.put("many", value);
            assertFails(RecruitFormErrorCode.ANSWER_INVALID,
                () -> service.acceptAnswers(RecruitType.CORE, 1, answers));
        }
        Map<String, Object> missing = validAnswers();
        missing.remove("one");
        assertFails(RecruitFormErrorCode.ANSWER_INVALID,
            () -> service.acceptAnswers(RecruitType.CORE, 1, missing));
    }

    @Test
    void 바뀌기_전_양식으로_쓴_답변은_다시_확인하게_한다() {
        saveEveryType();

        assertFails(RecruitFormErrorCode.FORM_CHANGED,
            () -> service.acceptAnswers(RecruitType.CORE, 0, validAnswers()));
        Map<String, Object> removed = validAnswers();
        removed.put("motivation", "지운 질문의 답");
        assertFails(RecruitFormErrorCode.FORM_CHANGED,
            () -> service.acceptAnswers(RecruitType.CORE, null, removed));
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
