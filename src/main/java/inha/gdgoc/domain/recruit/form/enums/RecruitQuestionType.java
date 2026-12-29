package inha.gdgoc.domain.recruit.form.enums;

import static inha.gdgoc.domain.recruit.form.enums.RecruitQuestionSetting.MAX_FILES;
import static inha.gdgoc.domain.recruit.form.enums.RecruitQuestionSetting.MAX_LENGTH;
import static inha.gdgoc.domain.recruit.form.enums.RecruitQuestionSetting.OPTIONS;
import static inha.gdgoc.domain.recruit.form.enums.RecruitQuestionSetting.ROWS;
import static inha.gdgoc.domain.recruit.form.enums.RecruitQuestionSetting.TIME_SLOTS;

import java.util.Set;

/** 지원서 질문의 답변 유형. 유형을 늘리면 {@code RecruitAnswerValidator} 와 웹의 입력칸도 함께 고쳐야 한다. */
public enum RecruitQuestionType {
    SHORT_TEXT(MAX_LENGTH),
    LONG_TEXT(MAX_LENGTH),
    LINK,
    SINGLE_CHOICE(OPTIONS),
    MULTI_CHOICE(OPTIONS),
    DROPDOWN(OPTIONS),
    /** 행마다 하나를 고르는 표. 선택지가 열이 된다. */
    SINGLE_GRID(OPTIONS, ROWS),
    /** 행마다 여러 개를 고르는 표. */
    MULTI_GRID(OPTIONS, ROWS),
    SCALE(RecruitQuestionSetting.SCALE),
    RATING(RecruitQuestionSetting.SCALE),
    DATE,
    TIME,
    /** 면접 기간 안에서 가능한 일시를 모두 고른다. 운영진 지원서에서만 쓴다. */
    INTERVIEW_TIME(TIME_SLOTS),
    FILE(MAX_FILES),
    AGREEMENT;

    private final Set<RecruitQuestionSetting> settings;

    RecruitQuestionType(RecruitQuestionSetting... settings) {
        this.settings = Set.of(settings);
    }

    public boolean needs(RecruitQuestionSetting setting) {
        return settings.contains(setting);
    }

    /** 선택지에 없는 답을 직접 적는 「기타」를 둘 수 있는 유형인지. */
    public boolean canAllowOther() {
        return this == SINGLE_CHOICE || this == MULTI_CHOICE;
    }
}
