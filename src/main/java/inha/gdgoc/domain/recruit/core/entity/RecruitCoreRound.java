package inha.gdgoc.domain.recruit.core.entity;

import inha.gdgoc.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 지금 모집 중인 운영진 회차와 차수. 행은 항상 하나다. */
@Entity
@Table(name = "recruit_core_round")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecruitCoreRound extends BaseEntity {

    public static final short SINGLE_ID = 1;

    @Id
    @Column(name = "id")
    private Short id;

    @Column(name = "session", nullable = false, length = 32)
    private String session;

    @Column(name = "round", nullable = false)
    private int round;

    /** 마지막으로 바꾼 사람. 마이그레이션이 넣은 첫 값에는 없다. */
    @Column(name = "updated_by")
    private Long updatedBy;

    public static RecruitCoreRound create(String session, int round, Long updatedBy) {
        RecruitCoreRound row = new RecruitCoreRound();
        row.id = SINGLE_ID;
        row.change(session, round, updatedBy);
        return row;
    }

    public void change(String session, int round, Long updatedBy) {
        this.session = session;
        this.round = round;
        this.updatedBy = updatedBy;
    }
}
