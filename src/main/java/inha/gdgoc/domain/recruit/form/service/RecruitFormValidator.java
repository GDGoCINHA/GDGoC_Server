package inha.gdgoc.domain.recruit.form.service;

import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import inha.gdgoc.domain.recruit.form.dto.RecruitTeamFormPayload;
import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionSetting;
import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;
import inha.gdgoc.domain.recruit.form.exception.RecruitFormErrorCode;
import inha.gdgoc.global.exception.BusinessException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 애너테이션으로 볼 수 없는 규칙을 본다 — 질문끼리의 중복, 유형과 설정의 짝. */
final class RecruitFormValidator {

    private RecruitFormValidator() {}

    static void validate(RecruitType recruitType, RecruitFormPayload form) {
        // 부원은 면접이 없어 고를 기간도 없다.
        validateQuestions(form.questions(), recruitType == RecruitType.CORE);
    }

    /** 면접 가능 일시는 팀과 상관없이 한 번만 묻는다. */
    static void validate(RecruitTeamFormPayload form) {
        validateQuestions(form.questions(), false);
    }

    private static void validateQuestions(List<RecruitFormQuestion> questions, boolean allowInterviewTime) {
        Set<String> ids = new HashSet<>();
        for (RecruitFormQuestion question : questions) {
            if (!ids.add(question.id())) {
                throw invalid(question, "질문 ID가 겹칩니다.");
            }
            if (question.type() == RecruitQuestionType.INTERVIEW_TIME && !allowInterviewTime) {
                throw invalid(question, "운영진 지원서의 공통 질문에서만 쓸 수 있는 유형입니다.");
            }
            validateSettings(question);
            validateChoice(question);
            validateRange(question);
        }
    }

    private static void validateSettings(RecruitFormQuestion question) {
        for (RecruitQuestionSetting setting : RecruitQuestionSetting.values()) {
            if (question.type().needs(setting) != setting.isSetOn(question)) {
                throw invalid(question, setting.getLabel() + " 설정이 답변 유형과 맞지 않습니다.");
            }
        }
        if (question.allowOther() && !question.type().canAllowOther()) {
            throw invalid(question, "「기타」를 둘 수 없는 유형입니다.");
        }
    }

    private static void validateChoice(RecruitFormQuestion question) {
        if (hasDuplicates(question.options())) {
            throw invalid(question, "같은 선택지가 두 개 이상 있습니다.");
        }
        if (hasDuplicates(question.rows())) {
            throw invalid(question, "같은 행이 두 개 이상 있습니다.");
        }
        if (question.maxSelections() == null) {
            return;
        }
        int choices = question.options() == null ? 0 : question.options().size() + (question.allowOther() ? 1 : 0);
        if (question.type() != RecruitQuestionType.MULTI_CHOICE || question.maxSelections() > choices) {
            throw invalid(question, "최대 선택 수가 올바르지 않습니다.");
        }
    }

    private static void validateRange(RecruitFormQuestion question) {
        if (question.type() == RecruitQuestionType.RATING && question.scale().min() != 1) {
            throw invalid(question, "별점은 1부터 시작합니다.");
        }
        if (question.timeSlots() != null && !question.timeSlots().dividesEvenly()) {
            throw invalid(question, "시작과 종료 사이를 시간 간격으로 나눌 수 없습니다.");
        }
    }

    private static boolean hasDuplicates(List<String> items) {
        return items != null && new HashSet<>(items).size() != items.size();
    }

    private static BusinessException invalid(RecruitFormQuestion question, String reason) {
        return new BusinessException(
            RecruitFormErrorCode.FORM_INVALID, "「" + question.label() + "」 " + reason);
    }
}
