package inha.gdgoc.domain.recruit.core.dto.response;

import static inha.gdgoc.domain.recruit.form.enums.RecruitQuestionType.LONG_TEXT;

import inha.gdgoc.domain.recruit.form.dto.RecruitFormAnswer;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import java.time.Instant;
import java.util.List;

public record RecruitCoreApplicantDetailResponse(
    Long applicationId,
    String session,
    int round,
    RecruitCoreApplicationSnapshotResponse snapshot,
    String team,
    String motivation,
    String wish,
    String strengths,
    String pledge,
    List<RecruitFormAnswer> formAnswers,
    List<String> fileUrls,
    RecruitCoreResultStatus resultStatus,
    RecruitCoreApplicationReviewResponse review,
    List<RecruitCorePreviousApplicationResponse> previousApplications,
    Instant createdAt,
    Instant updatedAt
) {

    // fileUrls 는 반드시 호출부에서 S3 URL 로 변환해 넘긴다.
    // 엔티티에 저장된 값은 S3 키이므로, 그대로 내려주면 클라이언트에서 링크가 열리지 않는다.
    public static RecruitCoreApplicantDetailResponse from(RecruitCoreApplication entity, List<String> fileUrls) {
        return from(entity, fileUrls, true);
    }

    /** 심사하는 사람이 보는 상세. 같은 회차의 앞 차수 지원서를 함께 알려 준다. */
    public static RecruitCoreApplicantDetailResponse forReviewer(
        RecruitCoreApplication entity,
        List<String> fileUrls,
        List<RecruitCorePreviousApplicationResponse> previousApplications
    ) {
        return build(entity, fileUrls, true, previousApplications);
    }

    /**
     * {@code includeReview} 가 false 면 검토 정보를 뺀다.
     *
     * <p>지원자 본인도 이 DTO 로 자기 지원서를 본다(마이페이지). 검토자 ID 와 내부 메모는
     * 합격/불합격 판단 근거라 지원자에게 보일 값이 아니다. 화면에서 안 그리는 것만으로는
     * 부족하다 — 응답에 실려 나가면 개발자 도구로 그대로 읽힌다.
     */
    public static RecruitCoreApplicantDetailResponse from(
        RecruitCoreApplication entity,
        List<String> fileUrls,
        boolean includeReview
    ) {
        return build(entity, fileUrls, includeReview, List.of());
    }

    /** 양식을 고칠 수 있기 전에 낸 지원서는 그때의 고정 질문으로 돌려준다. */
    private static List<RecruitFormAnswer> formAnswersOf(RecruitCoreApplication entity) {
        if (entity.getFormAnswers() != null) {
            return entity.getFormAnswers();
        }
        return List.of(
            new RecruitFormAnswer("motivation", LONG_TEXT, "지원 동기", entity.getMotivation()),
            new RecruitFormAnswer("wish", LONG_TEXT, "희망 역할 및 수행하고 싶은 업무", entity.getWish()),
            new RecruitFormAnswer("strengths", LONG_TEXT, "본인의 강점", entity.getStrengths()),
            new RecruitFormAnswer("pledge", LONG_TEXT, "각오", entity.getPledge()));
    }

    private static RecruitCoreApplicantDetailResponse build(
        RecruitCoreApplication entity,
        List<String> fileUrls,
        boolean includeReview,
        List<RecruitCorePreviousApplicationResponse> previousApplications
    ) {
        return new RecruitCoreApplicantDetailResponse(
            entity.getId(),
            entity.getSession(),
            entity.getRound(),
            RecruitCoreApplicationSnapshotResponse.from(entity),
            entity.getTeam(),
            entity.getMotivation(),
            entity.getWish(),
            entity.getStrengths(),
            entity.getPledge(),
            formAnswersOf(entity),
            fileUrls,
            entity.getResultStatus(),
            includeReview ? RecruitCoreApplicationReviewResponse.from(entity) : null,
            previousApplications,
            entity.getCreatedAt(),
            entity.getUpdatedAt()
        );
    }
}
