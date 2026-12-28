package inha.gdgoc.domain.semester.entity;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.enums.SemesterStatus;
import inha.gdgoc.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 운영 중이거나 지난 학기. ACTIVE 는 항상 하나이고, 운영진이 전환할 때만 바뀐다. */
@Entity
@Table(name = "semester")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Semester extends BaseEntity {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "code", length = 10)
    private AdmissionSemester code;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private SemesterStatus status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    /** 전환을 실행한 사람. 관리자 전용 계정으로 실행하면 비어 있다. */
    @Column(name = "closed_by")
    private Long closedBy;

    public static Semester start(AdmissionSemester code, Instant startedAt) {
        Semester semester = new Semester();
        semester.code = code;
        semester.status = SemesterStatus.ACTIVE;
        semester.startedAt = startedAt;
        return semester;
    }

    public void close(Long closedBy, Instant closedAt) {
        this.status = SemesterStatus.CLOSED;
        this.closedBy = closedBy;
        this.closedAt = closedAt;
    }
}
