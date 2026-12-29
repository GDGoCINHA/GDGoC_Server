package inha.gdgoc.domain.recruit.form;

import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import inha.gdgoc.domain.recruit.form.dto.RecruitPrivacyRow;
import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;
import java.util.List;

/** 양식 테스트가 함께 쓰는 질문과 양식. */
public final class RecruitFormFixtures {

    private RecruitFormFixtures() {}

    public static RecruitFormPayload form(RecruitFormQuestion... questions) {
        return new RecruitFormPayload(
            List.of(), List.of(questions), null,
            List.of(new RecruitPrivacyRow("모집", List.of("선발"), "이름", "임기 종료 시까지")));
    }

    public static RecruitFormQuestion text(String id, String label, boolean required, int maxLength) {
        return new RecruitFormQuestion(
            id, RecruitQuestionType.LONG_TEXT, label, null, required, null, maxLength, null);
    }

    public static RecruitFormQuestion choice(
        String id, RecruitQuestionType type, Integer maxSelections, String... options) {
        return new RecruitFormQuestion(id, type, id, null, true, List.of(options), null, maxSelections);
    }

    public static RecruitFormQuestion plain(String id, RecruitQuestionType type, boolean required) {
        return new RecruitFormQuestion(id, type, id, null, required, null, null, null);
    }
}
