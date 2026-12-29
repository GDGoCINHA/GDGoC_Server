package inha.gdgoc.domain.recruit.form.service;

import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import inha.gdgoc.domain.recruit.form.exception.RecruitFormErrorCode;
import inha.gdgoc.global.exception.BusinessException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;

/** 답변 하나를 질문의 유형과 제한에 맞는지 본다. 화면도 같은 검사를 하지만 실제 차단은 여기서 한다. */
final class RecruitAnswerValidator {

    private RecruitAnswerValidator() {}

    /** @return 저장할 값. 답하지 않은 선택 질문이면 null */
    static Object validate(RecruitFormQuestion question, Object value) {
        if (isEmpty(value)) {
            if (question.required()) {
                throw invalid(question, "필수 질문입니다.");
            }
            return null;
        }
        return switch (question.type()) {
            case SHORT_TEXT, LONG_TEXT -> text(question, value);
            case SINGLE_CHOICE, DROPDOWN -> choice(question, value);
            case MULTI_CHOICE -> choices(question, value);
            case DATE -> date(question, value);
            case AGREEMENT -> agreement(question, value);
        };
    }

    private static boolean isEmpty(Object value) {
        return value == null
            || value instanceof String text && text.isBlank()
            || value instanceof List<?> list && list.isEmpty();
    }

    private static String text(RecruitFormQuestion question, Object value) {
        String text = string(question, value);
        if (text.length() > question.maxLength()) {
            throw invalid(question, question.maxLength() + "자까지 쓸 수 있습니다.");
        }
        return text;
    }

    private static String choice(RecruitFormQuestion question, Object value) {
        String selected = string(question, value);
        if (!question.options().contains(selected)) {
            throw invalid(question, "선택지에 없는 답변입니다.");
        }
        return selected;
    }

    private static List<String> choices(RecruitFormQuestion question, Object value) {
        if (!(value instanceof List<?> items)) {
            throw invalid(question, "답변 형식이 올바르지 않습니다.");
        }
        List<String> selected = items.stream().map(item -> choice(question, item)).toList();
        if (new HashSet<>(selected).size() != selected.size()) {
            throw invalid(question, "같은 선택지를 두 번 골랐습니다.");
        }
        if (question.maxSelections() != null && selected.size() > question.maxSelections()) {
            throw invalid(question, "최대 " + question.maxSelections() + "개까지 고를 수 있습니다.");
        }
        return selected;
    }

    private static String date(RecruitFormQuestion question, Object value) {
        try {
            return LocalDate.parse(string(question, value)).toString();
        } catch (DateTimeParseException ex) {
            throw invalid(question, "날짜 형식이 올바르지 않습니다.");
        }
    }

    private static Boolean agreement(RecruitFormQuestion question, Object value) {
        if (!(value instanceof Boolean agreed)) {
            throw invalid(question, "답변 형식이 올바르지 않습니다.");
        }
        if (question.required() && !agreed) {
            throw invalid(question, "동의가 필요합니다.");
        }
        return agreed;
    }

    private static String string(RecruitFormQuestion question, Object value) {
        if (!(value instanceof String text)) {
            throw invalid(question, "답변 형식이 올바르지 않습니다.");
        }
        return text;
    }

    private static BusinessException invalid(RecruitFormQuestion question, String reason) {
        return new BusinessException(
            RecruitFormErrorCode.ANSWER_INVALID, "「" + question.label() + "」 " + reason);
    }
}
