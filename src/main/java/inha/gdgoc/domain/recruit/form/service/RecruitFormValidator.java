package inha.gdgoc.domain.recruit.form.service;

import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;
import inha.gdgoc.domain.recruit.form.exception.RecruitFormErrorCode;
import inha.gdgoc.global.exception.BusinessException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 애너테이션으로 볼 수 없는 규칙을 본다 — 질문끼리의 중복, 유형과 설정의 짝. */
final class RecruitFormValidator {

    private RecruitFormValidator() {}

    static void validate(RecruitFormPayload form) {
        Set<String> ids = new HashSet<>();
        for (RecruitFormQuestion question : form.questions()) {
            if (!ids.add(question.id())) {
                throw invalid(question, "질문 ID가 겹칩니다.");
            }
            validateText(question);
            validateChoice(question);
        }
    }

    private static void validateText(RecruitFormQuestion question) {
        if (question.type().isText() == (question.maxLength() == null)) {
            throw invalid(question, question.type().isText()
                ? "글자 수를 입력해 주세요."
                : "글자 수를 정할 수 없는 유형입니다.");
        }
    }

    private static void validateChoice(RecruitFormQuestion question) {
        List<String> options = question.options() == null ? List.of() : question.options();
        if (question.type().isChoice() == options.isEmpty()) {
            throw invalid(question, question.type().isChoice()
                ? "선택지를 하나 이상 만들어 주세요."
                : "선택지를 둘 수 없는 유형입니다.");
        }
        if (new HashSet<>(options).size() != options.size()) {
            throw invalid(question, "같은 선택지가 두 개 이상 있습니다.");
        }
        if (question.maxSelections() != null
            && (question.type() != RecruitQuestionType.MULTI_CHOICE || question.maxSelections() > options.size())) {
            throw invalid(question, "최대 선택 수가 올바르지 않습니다.");
        }
    }

    private static BusinessException invalid(RecruitFormQuestion question, String reason) {
        return new BusinessException(
            RecruitFormErrorCode.FORM_INVALID, "「" + question.label() + "」 " + reason);
    }
}
