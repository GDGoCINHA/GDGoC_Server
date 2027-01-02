package inha.gdgoc.domain.recruit.member.dto.response;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import inha.gdgoc.domain.recruit.form.dto.RecruitAnswerFile;
import inha.gdgoc.domain.recruit.member.entity.Answer;
import inha.gdgoc.domain.recruit.member.enums.InputType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public record AnswerResponse(
        Long id,
        InputType inputType,
        Object responseValue
) {
    public static AnswerResponse from(Answer answer, ObjectMapper om, Function<String, RecruitAnswerFile> fileDescriber) {
        Object value = storedProofFile(answer, om)
                .<Object>map(stored -> fileDescriber.apply(stored).url())
                .orElseGet(() -> toFriendlyValue(answer.getResponseValue(), om));
        return new AnswerResponse(
                answer.getId(),
                answer.getInputType(),
                value
        );
    }

    /** 재학 증빙으로 저장된 S3 키. 증빙이 아닌 답이거나 비어 있으면 없다. */
    public static Optional<String> storedProofFile(Answer answer, ObjectMapper om) {
        return answer.getInputType() == InputType.PROOF_FILE
                && toFriendlyValue(answer.getResponseValue(), om) instanceof String stored
                && !stored.isBlank()
                ? Optional.of(stored)
                : Optional.empty();
    }

    private static Object toFriendlyValue(String json, ObjectMapper om) {
        if (json == null || json.isBlank()) return null;
        try {
            JsonNode node = om.readTree(json);

            if (node.isTextual()) {
                return node.asText();
            }
            if (node.isArray()) {
                return om.convertValue(node, new TypeReference<List<Object>>() {});
            }
            if (node.isObject()) {
                return om.convertValue(node, new TypeReference<Map<String, Object>>() {});
            }
            if (node.isNumber()) {
                return node.numberValue();
            }
            if (node.isBoolean()) {
                return node.booleanValue();
            }
            return null;
        } catch (Exception e) {
            return json;
        }
    }
}