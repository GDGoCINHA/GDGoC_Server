package inha.gdgoc.domain.recruit.core.entity;

import inha.gdgoc.domain.recruit.core.enums.RecruitCoreReviewNoteKind;
import inha.gdgoc.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 심사하는 사람이 남긴 댓글이나 면접 기록. 지원자에게는 보이지 않는다. */
@Entity
@Table(name = "core_recruit_review_note")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecruitCoreReviewNote extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 32)
    private RecruitCoreReviewNoteKind kind;

    /** 면접 질문. 댓글에는 없다. */
    @Column(name = "question", length = 500)
    private String question;

    /** 댓글 내용이나 지원자의 답변. */
    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    /** 계정이 지워지면 비고 이름만 남는다. */
    @Column(name = "author_id")
    private Long authorId;

    @Column(name = "author_name", nullable = false)
    private String authorName;

    public static RecruitCoreReviewNote of(
        Long applicationId, RecruitCoreReviewNoteKind kind, String question, String content,
        Long authorId, String authorName) {
        RecruitCoreReviewNote note = new RecruitCoreReviewNote();
        note.applicationId = applicationId;
        note.kind = kind;
        note.authorId = authorId;
        note.authorName = authorName;
        note.change(question, content);
        return note;
    }

    public void change(String question, String content) {
        this.question = question;
        this.content = content;
    }

    public boolean isWrittenBy(Long userId) {
        return userId != null && userId.equals(authorId);
    }
}
