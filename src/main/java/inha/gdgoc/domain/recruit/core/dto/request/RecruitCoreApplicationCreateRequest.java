package inha.gdgoc.domain.recruit.core.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 운영진 지원서 제출.
 *
 * <p>질문은 운영 페이지에서 바뀌므로 답변을 {@code answers} 로 받는다. {@code motivation} 등 네 칸은 양식이
 * 고정이던 때의 화면이 보내는 값이다. 어느 쪽이든 필수 여부는 저장된 양식으로 검사한다.
 *
 * <p>{@code teamAnswers} 는 희망 팀의 질문에 단 답변이다. 공통 질문과 id 가 겹쳐도 섞이지 않게 따로 받는다.
 */
public record RecruitCoreApplicationCreateRequest(
    @Valid @NotNull RecruitCoreApplicationSnapshotRequest snapshot,
    @NotBlank String team,
    String motivation,
    String wish,
    String strengths,
    String pledge,
    @NotNull @Size(min = 0) List<@NotBlank String> fileUrls,
    Integer formRevision,
    Map<String, Object> answers,
    Integer teamFormRevision,
    Map<String, Object> teamAnswers
) {

    /** 질문 id 로 찾는 답변. 예전 네 칸의 이름은 기본 양식의 질문 id 와 같다. */
    public Map<String, Object> answersByQuestionId() {
        if (answers != null) {
            return answers;
        }
        Map<String, Object> legacy = new HashMap<>();
        putIfPresent(legacy, "motivation", motivation);
        putIfPresent(legacy, "wish", wish);
        putIfPresent(legacy, "strengths", strengths);
        putIfPresent(legacy, "pledge", pledge);
        return legacy;
    }

    public Map<String, Object> teamAnswersByQuestionId() {
        return teamAnswers == null ? Map.of() : teamAnswers;
    }

    private static void putIfPresent(Map<String, Object> target, String questionId, String value) {
        if (value != null) {
            target.put(questionId, value);
        }
    }

    public record RecruitCoreApplicationSnapshotRequest(
        @NotBlank String name,
        @NotBlank String studentId,
        @NotBlank String phone,
        @NotBlank String major,
        @NotBlank @Email String email
    ) {
    }
}
