package inha.gdgoc.domain.recruit.form.dto;

import inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType;

/**
 * 제출한 답변 하나. 질문 문구와 유형까지 함께 저장해, 양식이 바뀌어도 지원서는 낸 그대로 보인다.
 *
 * @param value 문자열, 문자열 목록, 불린 중 하나. 답하지 않은 선택 질문은 null
 */
public record RecruitFormAnswer(String questionId, RecruitQuestionType type, String label, Object value) {}
