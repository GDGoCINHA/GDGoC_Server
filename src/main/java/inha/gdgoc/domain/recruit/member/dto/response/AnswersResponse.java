package inha.gdgoc.domain.recruit.member.dto.response;

import com.fasterxml.jackson.databind.ObjectMapper;
import inha.gdgoc.domain.recruit.member.entity.Answer;
import inha.gdgoc.domain.recruit.member.enums.InputType;
import java.util.List;

public record AnswersResponse(
        List<AnswerResponse> answers
) {
    /** 증빙 파일의 답은 S3 키라 싣지 않는다. {@link SpecifiedMemberResponse#proofFile()} 로 따로 준다. */
    public static AnswersResponse from(List<Answer> entities, ObjectMapper objectMapper) {
        return new AnswersResponse(
                entities.stream()
                        .filter(answer -> answer.getInputType() != InputType.PROOF_FILE)
                        .map(answer -> AnswerResponse.from(answer, objectMapper))
                        .toList()
        );
    }
}
