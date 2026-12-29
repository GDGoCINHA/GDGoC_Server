package inha.gdgoc.domain.recruit.member.dto.response;

import static inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType.LONG_TEXT;
import static inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType.MULTI_CHOICE;

import inha.gdgoc.domain.recruit.form.dto.RecruitFormAnswer;
import inha.gdgoc.domain.recruit.member.enums.InputType;
import com.fasterxml.jackson.databind.ObjectMapper;
import inha.gdgoc.domain.recruit.member.entity.Answer;
import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import java.util.List;
import java.util.function.UnaryOperator;
import java.time.Instant;

public record SpecifiedMemberResponse(
        Long id,
        String name,
        String enrolledClassification,
        String phoneNumber,
        String email,
        String gender,
        String birth,
        String major,
        String studentId,
        AdmissionSemester admissionSemester,
        boolean isPayed,
        Instant createdAt,
        Instant updatedAt,
        AnswersResponse answers,
        /** 제출 당시의 질문과 답변. 증빙 파일은 질문이 아니라 answers 에만 있다. */
        List<RecruitFormAnswer> formAnswers
) {

    public static SpecifiedMemberResponse from(
            RecruitMember member,
            List<Answer> answers,
            ObjectMapper objectMapper,
            UnaryOperator<String> fileUrlSigner
    ) {
        AnswersResponse answersResponse = AnswersResponse.from(answers, objectMapper, fileUrlSigner);
        return new SpecifiedMemberResponse(
                member.getId(),
                member.getName(),
                member.getEnrolledClassification() != null ? member.getEnrolledClassification().name() : null,
                member.getPhoneNumber(),
                member.getEmail(),
                member.getGender() != null ? member.getGender().name() : null,
                member.getBirth() != null ? member.getBirth().toString() : null,
                member.getMajor(),
                member.getStudentId(),
                member.getAdmissionSemester(),
                Boolean.TRUE.equals(member.getIsPayed()),
                member.getCreatedAt(),
                member.getUpdatedAt(),
                answersResponse,
                member.getFormAnswers() != null
                        ? RecruitFormAnswer.withFileLinks(member.getFormAnswers(), fileUrlSigner)
                        : toFormAnswers(answersResponse.answers())
        );
    }

    /** 양식을 고칠 수 있기 전에 낸 지원서는 그때의 고정 질문으로 돌려준다. */
    private static List<RecruitFormAnswer> toFormAnswers(List<AnswerResponse> answers) {
        return answers.stream()
                .filter(answer -> answer.inputType() != InputType.PROOF_FILE)
                .map(answer -> new RecruitFormAnswer(
                        answer.inputType().getQuestion(),
                        answer.responseValue() instanceof List<?> ? MULTI_CHOICE : LONG_TEXT,
                        answer.inputType().getLabel(),
                        answer.responseValue()))
                .toList();
    }
}
