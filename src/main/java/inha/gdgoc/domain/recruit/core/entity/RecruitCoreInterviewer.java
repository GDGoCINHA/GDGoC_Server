package inha.gdgoc.domain.recruit.core.entity;

import inha.gdgoc.domain.recruit.core.enums.RecruitCoreVote;
import inha.gdgoc.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 지원자 한 명의 면접관과 그 투표. */
@Entity
@Table(
    name = "core_recruit_interviewer",
    uniqueConstraints = @UniqueConstraint(
        name = "ux_core_recruit_interviewer_application_user",
        columnNames = {"application_id", "user_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecruitCoreInterviewer extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    /** 계정이 지워지면 비고 이름만 남는다. */
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_name", nullable = false)
    private String userName;

    /** 미리 정한 면접관이 아니라 모자란 자리를 채운 사람인지. */
    @Column(name = "substitute", nullable = false)
    private boolean substitute;

    @Enumerated(EnumType.STRING)
    @Column(name = "vote", length = 16)
    private RecruitCoreVote vote;

    @Column(name = "vote_comment", length = 1000)
    private String voteComment;

    @Column(name = "voted_at")
    private Instant votedAt;

    public static RecruitCoreInterviewer of(Long applicationId, Long userId, String userName, boolean substitute) {
        RecruitCoreInterviewer interviewer = new RecruitCoreInterviewer();
        interviewer.applicationId = applicationId;
        interviewer.userId = userId;
        interviewer.userName = userName;
        interviewer.substitute = substitute;
        return interviewer;
    }

    public void vote(RecruitCoreVote vote, String comment, Instant now) {
        this.vote = vote;
        this.voteComment = comment;
        this.votedAt = now;
    }

    public void cancelVote() {
        vote(null, null, null);
    }

    public boolean hasVoted() {
        return vote != null;
    }

    public boolean isUser(Long userId) {
        return userId != null && userId.equals(this.userId);
    }
}
