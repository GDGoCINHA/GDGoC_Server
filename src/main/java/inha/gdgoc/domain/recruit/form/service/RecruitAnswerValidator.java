package inha.gdgoc.domain.recruit.form.service;

import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;
import inha.gdgoc.domain.recruit.form.exception.RecruitFormErrorCode;
import inha.gdgoc.domain.resource.exception.ResourceErrorCode;
import inha.gdgoc.domain.resource.exception.ResourceException;
import inha.gdgoc.global.exception.BusinessException;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** 답변 하나를 질문의 유형과 제한에 맞는지 본다. 화면도 같은 검사를 하지만 실제 차단은 여기서 한다. */
final class RecruitAnswerValidator {

    private static final int MAX_OTHER_LENGTH = 200;
    private static final int MAX_LINK_LENGTH = 1000;

    private RecruitAnswerValidator() {}

    /** @return 저장할 값. 답하지 않은 선택 질문이면 null */
    static Object validate(RecruitFormQuestion question, Object value, RecruitAnswerContext context) {
        if (isEmpty(value)) {
            if (question.required() && isAnswerable(question, context)) {
                throw invalid(question, "필수 질문입니다.");
            }
            return null;
        }
        return switch (question.type()) {
            case SHORT_TEXT, LONG_TEXT -> text(question, value);
            case LINK -> link(question, value);
            case SINGLE_CHOICE, DROPDOWN -> choice(question, value);
            case MULTI_CHOICE -> choices(question, value);
            case SINGLE_GRID, MULTI_GRID -> grid(question, value);
            case SCALE, RATING -> scale(question, value);
            case DATE -> date(question, value);
            case TIME -> time(question, value);
            case INTERVIEW_TIME -> interviewTimes(question, value, context);
            case FILE -> files(question, value, context);
            case AGREEMENT -> agreement(question, value);
        };
    }

    /** 면접 기간을 아직 정하지 않았으면 고를 일시가 없으므로 비워 둔 채 받는다. */
    private static boolean isAnswerable(RecruitFormQuestion question, RecruitAnswerContext context) {
        return question.type() != RecruitQuestionType.INTERVIEW_TIME || context.hasInterviewPeriod();
    }

    private static boolean isEmpty(Object value) {
        return value == null
            || value instanceof String text && text.isBlank()
            || value instanceof List<?> list && list.isEmpty()
            || value instanceof Map<?, ?> map && map.isEmpty();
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
        if (question.options().contains(selected)) {
            return selected;
        }
        if (!question.allowOther() || selected.isBlank()) {
            throw invalid(question, "선택지에 없는 답변입니다.");
        }
        if (selected.length() > MAX_OTHER_LENGTH) {
            throw invalid(question, "기타는 " + MAX_OTHER_LENGTH + "자까지 쓸 수 있습니다.");
        }
        return selected.trim();
    }

    private static List<String> choices(RecruitFormQuestion question, Object value) {
        List<String> selected = distinct(question, value).stream().map(item -> choice(question, item)).toList();
        if (question.maxSelections() != null && selected.size() > question.maxSelections()) {
            throw invalid(question, "최대 " + question.maxSelections() + "개까지 고를 수 있습니다.");
        }
        long others = selected.stream().filter(item -> !question.options().contains(item)).count();
        if (others > 1) {
            throw invalid(question, "기타는 하나만 적을 수 있습니다.");
        }
        return selected;
    }

    /** 행 → 답변으로 받아 양식의 행 순서대로 담는다. 필수면 모든 행에 답해야 한다. */
    private static List<Map<String, Object>> grid(RecruitFormQuestion question, Object value) {
        if (!(value instanceof Map<?, ?> selected) || !question.rows().containsAll(selected.keySet())) {
            throw invalid(question, "답변 형식이 올바르지 않습니다.");
        }
        List<Map<String, Object>> answers = new ArrayList<>();
        for (String row : question.rows()) {
            Object rowValue = selected.get(row);
            if (isEmpty(rowValue)) {
                if (question.required()) {
                    throw invalid(question, "모든 행에 답해 주세요.");
                }
                continue;
            }
            List<String> choices = question.type() == RecruitQuestionType.MULTI_GRID
                ? choices(question, rowValue)
                : List.of(choice(question, rowValue));
            answers.add(Map.of("row", row, "choices", choices));
        }
        return answers.isEmpty() ? null : List.copyOf(answers);
    }

    private static Integer scale(RecruitFormQuestion question, Object value) {
        if (!(value instanceof Integer number)
            || number < question.scale().min() || number > question.scale().max()) {
            throw invalid(question, "척도 안의 값을 골라 주세요.");
        }
        return number;
    }

    /** 심사하는 사람이 누르는 주소다. 스크립트를 실행하는 주소가 섞이지 않게 http(s) 만 받는다. */
    private static String link(RecruitFormQuestion question, Object value) {
        String link = string(question, value).trim();
        try {
            URI uri = new URI(link);
            boolean web = "https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme());
            if (web && uri.getHost() != null && link.length() <= MAX_LINK_LENGTH) {
                return link;
            }
        } catch (URISyntaxException ex) {
            // 아래에서 같은 안내로 거절한다.
        }
        throw invalid(question, "http:// 또는 https:// 로 시작하는 주소를 입력해 주세요.");
    }

    private static String time(RecruitFormQuestion question, Object value) {
        try {
            return LocalTime.parse(string(question, value)).truncatedTo(ChronoUnit.MINUTES).toString();
        } catch (DateTimeParseException ex) {
            throw invalid(question, "시각 형식이 올바르지 않습니다.");
        }
    }

    /**
     * 고른 일시를 이른 순서로 담는다.
     *
     * <p>면접 기간은 양식과 따로 바뀐다. 기간을 벗어난 일시는 작성하는 사이 기간이 바뀐 것이므로 양식이 바뀐
     * 것과 같이 다시 고르게 한다.
     */
    private static List<String> interviewTimes(
        RecruitFormQuestion question, Object value, RecruitAnswerContext context) {
        return distinct(question, value).stream()
            .map(item -> dateTime(question, item))
            .peek(at -> {
                if (!context.isInterviewDay(at.toLocalDate()) || !question.timeSlots().hasSlotAt(at.toLocalTime())) {
                    throw new BusinessException(RecruitFormErrorCode.FORM_CHANGED);
                }
            })
            .sorted()
            .map(LocalDateTime::toString)
            .toList();
    }

    private static LocalDateTime dateTime(RecruitFormQuestion question, Object value) {
        try {
            return LocalDateTime.parse(string(question, value));
        } catch (DateTimeParseException ex) {
            throw invalid(question, "일시 형식이 올바르지 않습니다.");
        }
    }

    /** 응답에서 이 키를 서명해 주므로, 남의 키를 받으면 남의 파일을 열어 주게 된다. */
    private static List<String> files(RecruitFormQuestion question, Object value, RecruitAnswerContext context) {
        List<String> keys = distinct(question, value).stream().map(item -> string(question, item)).toList();
        if (keys.size() > question.maxFiles()) {
            throw invalid(question, "파일은 " + question.maxFiles() + "개까지 올릴 수 있습니다.");
        }
        if (!keys.stream().allMatch(key -> key.startsWith(context.fileKeyPrefix()))) {
            throw new ResourceException(ResourceErrorCode.INVALID_FILE_KEY);
        }
        return keys;
    }

    private static List<?> distinct(RecruitFormQuestion question, Object value) {
        if (!(value instanceof List<?> items)) {
            throw invalid(question, "답변 형식이 올바르지 않습니다.");
        }
        if (new HashSet<>(items).size() != items.size()) {
            throw invalid(question, "같은 답을 두 번 골랐습니다.");
        }
        return items;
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
