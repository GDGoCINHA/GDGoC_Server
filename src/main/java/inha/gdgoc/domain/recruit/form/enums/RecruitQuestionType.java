package inha.gdgoc.domain.recruit.form.enums;

import lombok.Getter;

/** 지원서 질문의 답변 유형. 유형을 늘리면 {@code RecruitAnswerValidator} 와 웹의 입력칸도 함께 고쳐야 한다. */
@Getter
public enum RecruitQuestionType {
    SHORT_TEXT(true, false),
    LONG_TEXT(true, false),
    SINGLE_CHOICE(false, true),
    MULTI_CHOICE(false, true),
    DROPDOWN(false, true),
    DATE(false, false),
    AGREEMENT(false, false);

    /** 글자 수 제한이 있어야 하는 유형인지. */
    private final boolean text;

    /** 선택지가 있어야 하는 유형인지. */
    private final boolean choice;

    RecruitQuestionType(boolean text, boolean choice) {
        this.text = text;
        this.choice = choice;
    }
}
