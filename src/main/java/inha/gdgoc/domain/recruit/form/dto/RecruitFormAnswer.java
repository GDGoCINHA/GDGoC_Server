package inha.gdgoc.domain.recruit.form.dto;

import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;
import inha.gdgoc.domain.user.enums.TeamType;
import java.util.List;
import java.util.function.Function;

/**
 * 제출한 답변 하나. 질문 문구와 유형까지 함께 저장해, 양식이 바뀌어도 지원서는 낸 그대로 보인다.
 *
 * @param team 팀 질문이면 그 팀, 공통 질문이면 null. 팀 질문이 생기기 전 지원서도 null 이다
 * @param value 유형마다 모양이 다르다. 답하지 않은 선택 질문은 null
 *     <ul>
 *       <li>여러 개 고르는 유형과 면접 가능 일시: 문자열 목록
 *       <li>표: {@code {row, choices}} 목록. jsonb 는 키 순서를 지키지 않아 행을 키로 쓰지 않는다
 *       <li>척도와 별점: 정수, 동의: 불린
 *       <li>파일: 저장할 때는 S3 키 목록, 응답에서는 {@link RecruitAnswerFile} 목록
 *       <li>나머지: 문자열
 *     </ul>
 */
public record RecruitFormAnswer(
    String questionId, RecruitQuestionType type, String label, Object value, TeamType team) {

    public RecruitFormAnswer(String questionId, RecruitQuestionType type, String label, Object value) {
        this(questionId, type, label, value, null);
    }

    /** 파일 답변의 S3 키를 화면에 보일 파일 정보로 바꾼다. 지원서를 응답으로 내보내기 전에 반드시 거친다. */
    public static List<RecruitFormAnswer> withFiles(
        List<RecruitFormAnswer> answers, Function<String, RecruitAnswerFile> fileDescriber) {
        return answers.stream().map(answer -> answer.withFiles(fileDescriber)).toList();
    }

    /** 저장된 답변에 붙은 파일의 S3 키. */
    public List<String> storedFiles() {
        return type == RecruitQuestionType.FILE && value instanceof List<?> keys
            ? keys.stream().map(String::valueOf).toList()
            : List.of();
    }

    private RecruitFormAnswer withFiles(Function<String, RecruitAnswerFile> fileDescriber) {
        if (type != RecruitQuestionType.FILE || !(value instanceof List<?>)) {
            return this;
        }
        List<RecruitAnswerFile> files = storedFiles().stream().map(fileDescriber).toList();
        return new RecruitFormAnswer(questionId, type, label, files, team);
    }
}
