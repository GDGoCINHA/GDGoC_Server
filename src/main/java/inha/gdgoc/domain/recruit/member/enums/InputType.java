package inha.gdgoc.domain.recruit.member.enums;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Getter;

@Getter
public enum InputType {
    // Recruit Member
    INTERESTS("gdgInterest", "List", "관심 분야"),
    EXPECTED_ACTIVITY("gdgWish", "List", "하고 싶은 활동"),
    FEEDBACK("gdgFeedback", "String", "동아리 운영에 바라는 점"),
    PROOF_FILE("proofFileUrl", "String", "증빙 서류"),

    // Recruit Core
    CORE_MOTIVATION("motivation", "String", "지원 동기"),
    CORE_WISH("wish", "String", "희망 역할 및 수행하고 싶은 업무"),
    CORE_STRENGTHS("strengths", "String", "본인의 강점"),
    CORE_PLEDGE("pledge", "String", "각오"),
    CORE_FILE_URLS("fileUrls", "List", "첨부 파일"),

    // Legacy aliases (keep for existing DB rows / old payloads)
    @Deprecated APPLY_MOTIVATION("gdgUserMotive", "String", "지원 동기"),
    @Deprecated LIFE_STORY("gdgUserStory", "String", "살아온 이야기"),
    @Deprecated GDG_PERIOD("gdgPeriod", "List", "활동 기간"),
    @Deprecated ROUTE_TO_KNOW("gdgRoute", "String", "알게 된 경로"),
    @Deprecated WANT_TO_GET("gdgExpect", "String", "기대하는 것");

    private final String question;
    private final String dataType;
    /** 지원서를 다시 볼 때 보여줄 질문 문구. */
    private final String label;
    private static final Map<String, InputType> LOOKUP = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(InputType::getQuestion, Function.identity(), (first, second) -> first));

    InputType(String question, String dataType, String label) {
        this.question = question;
        this.dataType = dataType;
        this.label = label;
    }

    public static InputType fromQuestion(String question) {
        InputType inputType = LOOKUP.get(question);
        if (inputType != null) {
            return inputType;
        }
        throw new IllegalArgumentException("Invalid question value: " + question);
    }
}
