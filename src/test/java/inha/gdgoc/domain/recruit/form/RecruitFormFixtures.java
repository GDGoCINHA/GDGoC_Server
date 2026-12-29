package inha.gdgoc.domain.recruit.form;

import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import inha.gdgoc.domain.recruit.form.dto.RecruitPrivacyRow;
import inha.gdgoc.domain.recruit.form.dto.RecruitScale;
import inha.gdgoc.domain.recruit.form.dto.RecruitTeamFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitTimeSlots;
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

    public static RecruitTeamFormPayload teamForm(RecruitFormQuestion... questions) {
        return new RecruitTeamFormPayload(List.of(questions));
    }

    public static RecruitFormQuestion text(String id, String label, boolean required, int maxLength) {
        return new RecruitFormQuestion(
            id, RecruitQuestionType.LONG_TEXT, label, null, required, null, maxLength, null, false, null, null, null, null);
    }

    public static RecruitFormQuestion choice(
        String id, RecruitQuestionType type, Integer maxSelections, String... options) {
        return new RecruitFormQuestion(id, type, id, null, true, List.of(options), null, maxSelections, false, null, null, null, null);
    }

    public static RecruitFormQuestion plain(String id, RecruitQuestionType type, boolean required) {
        return new RecruitFormQuestion(id, type, id, null, required, null, null, null, false, null, null, null, null);
    }

    public static RecruitFormQuestion withOther(String id, RecruitQuestionType type, String... options) {
        return new RecruitFormQuestion(
            id, type, id, null, true, List.of(options), null, null, true, null, null, null, null);
    }

    public static RecruitFormQuestion grid(
        String id, RecruitQuestionType type, List<String> rows, String... options) {
        return new RecruitFormQuestion(
            id, type, id, null, true, List.of(options), null, null, false, rows, null, null, null);
    }

    public static RecruitFormQuestion scale(String id, RecruitQuestionType type, int min, int max) {
        return new RecruitFormQuestion(
            id, type, id, null, true, null, null, null, false, null, new RecruitScale(min, max, null, null), null, null);
    }

    public static RecruitFormQuestion interview(String id, String start, String end, int minutes) {
        return new RecruitFormQuestion(
            id, RecruitQuestionType.INTERVIEW_TIME, id, null, true, null, null, null, false, null, null,
            new RecruitTimeSlots(start, end, minutes), null);
    }

    public static RecruitFormQuestion file(String id, int maxFiles) {
        return new RecruitFormQuestion(
            id, RecruitQuestionType.FILE, id, null, true, null, null, null, false, null, null, null, maxFiles);
    }
}
