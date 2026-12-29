package inha.gdgoc.domain.recruit.form.service;

import inha.gdgoc.domain.recruit.common.dto.RecruitScheduleNotice;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 답변 검사에 필요하지만 양식에는 없는 값.
 *
 * @param fileKeyPrefix 지원자가 올린 파일의 S3 키가 시작하는 경로
 * @param interviewFrom 면접 첫날. 면접 기간을 정하지 않았으면 두 날짜 모두 null
 * @param interviewTo 면접 마지막 날. 이날도 포함한다
 */
record RecruitAnswerContext(String fileKeyPrefix, LocalDate interviewFrom, LocalDate interviewTo) {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    static RecruitAnswerContext of(String fileKeyPrefix, RecruitScheduleNotice notice) {
        if (notice.interviewOpenAt() == null || notice.interviewCloseAt() == null) {
            return withoutInterview(fileKeyPrefix);
        }
        return new RecruitAnswerContext(
            fileKeyPrefix,
            notice.interviewOpenAt().atZone(KST).toLocalDate(),
            notice.interviewCloseAt().atZone(KST).toLocalDate());
    }

    static RecruitAnswerContext withoutInterview(String fileKeyPrefix) {
        return new RecruitAnswerContext(fileKeyPrefix, null, null);
    }

    boolean hasInterviewPeriod() {
        return interviewFrom != null;
    }

    boolean isInterviewDay(LocalDate date) {
        return hasInterviewPeriod() && !date.isBefore(interviewFrom) && !date.isAfter(interviewTo);
    }
}
