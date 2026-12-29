package inha.gdgoc.domain.recruit.form.entity;

import inha.gdgoc.domain.recruit.form.enums.RecruitDocumentKind;
import inha.gdgoc.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 운영 페이지에서 고친 지원서 양식이나 안내 문구. 종류마다 최대 한 행이다. */
@Entity
@Table(name = "recruit_document")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecruitDocument extends BaseEntity {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "kind", length = 16)
    private RecruitDocumentKind kind;

    /** 검증을 통과한 문서를 JSON 문자열로 담는다. */
    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "revision", nullable = false)
    private int revision;

    @Column(name = "updated_by")
    private Long updatedBy;

    public static RecruitDocument create(RecruitDocumentKind kind, String content, Long updatedBy) {
        RecruitDocument document = new RecruitDocument();
        document.kind = kind;
        document.change(content, updatedBy);
        return document;
    }

    public void change(String content, Long updatedBy) {
        this.content = content;
        this.updatedBy = updatedBy;
        this.revision++;
    }
}
