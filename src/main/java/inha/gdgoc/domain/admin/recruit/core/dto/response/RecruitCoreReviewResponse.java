package inha.gdgoc.domain.admin.recruit.core.dto.response;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreInterviewer;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreReviewNote;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreReviewNoteKind;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreVote;
import java.time.Instant;
import java.util.List;

/**
 * 지원서 하나의 심사 상황. LEAD 이상만 본다.
 *
 * <p>지원자가 보는 응답과 섞이지 않도록 지원서 상세와 나눴다. 면접관 이름, 댓글, 투표가 실려 있다.
 */
public record RecruitCoreReviewResponse(
    RecruitCoreResultStatus resultStatus,
    /** 서류 통과 판단. 아직 면접으로 넘기지 않았으면 null. */
    Decision document,
    /** 최종 판단. 서류에서 불합격한 지원서도 여기에 담긴다. */
    Decision result,
    Interview interview,
    List<Interviewer> interviewers,
    int approvals,
    int requiredApprovals,
    int maxInterviewers,
    List<Note> notes,
    Permissions permissions) {

    /** @param byName 판단한 사람. 계정이 지워졌으면 null */
    public record Decision(Instant at, String byName, String note) {}

    public record Interview(Instant at, String location, String notice) {}

    public record Interviewer(
        Long userId, String name, boolean substitute, RecruitCoreVote vote, String comment, Instant votedAt) {

        public static Interviewer from(RecruitCoreInterviewer entity) {
            return new Interviewer(
                entity.getUserId(), entity.getUserName(), entity.isSubstitute(),
                entity.getVote(), entity.getVoteComment(), entity.getVotedAt());
        }
    }

    public record Note(
        Long id, RecruitCoreReviewNoteKind kind, String question, String content,
        String authorName, boolean mine, Instant createdAt, Instant updatedAt) {

        public static Note from(RecruitCoreReviewNote entity, Long viewerId) {
            return new Note(
                entity.getId(), entity.getKind(), entity.getQuestion(), entity.getContent(),
                entity.getAuthorName(), entity.isWrittenBy(viewerId), entity.getCreatedAt(), entity.getUpdatedAt());
        }
    }

    /** 보는 사람이 지금 할 수 있는 일. 실제 차단은 각 요청에서 다시 한다. */
    public record Permissions(
        boolean canEdit, boolean canStartInterview, boolean canVote, boolean canAccept, boolean canReject) {}
}
