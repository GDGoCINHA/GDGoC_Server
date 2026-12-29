package inha.gdgoc.domain.recruit.form.enums;

import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import java.util.List;
import java.util.function.Function;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 유형에 따라 필요한 설정. 필요한 유형에서는 반드시 채우고, 나머지 유형에서는 비워야 한다. */
@Getter
@RequiredArgsConstructor
public enum RecruitQuestionSetting {
    MAX_LENGTH("글자 수", RecruitFormQuestion::maxLength),
    OPTIONS("선택지", RecruitFormQuestion::options),
    ROWS("행", RecruitFormQuestion::rows),
    SCALE("척도", RecruitFormQuestion::scale),
    TIME_SLOTS("시간표", RecruitFormQuestion::timeSlots),
    MAX_FILES("파일 수", RecruitFormQuestion::maxFiles);

    private final String label;
    private final Function<RecruitFormQuestion, Object> reader;

    public boolean isSetOn(RecruitFormQuestion question) {
        Object value = reader.apply(question);
        return value instanceof List<?> list ? !list.isEmpty() : value != null;
    }
}
