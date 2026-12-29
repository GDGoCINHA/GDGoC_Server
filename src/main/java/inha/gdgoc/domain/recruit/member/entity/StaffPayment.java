package inha.gdgoc.domain.recruit.member.entity;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 부원 지원서가 없는 운영진이 그 학기 회비를 냈다는 기록. 행이 없으면 미납이다. */
@Entity
@Table(
    name = "staff_payment",
    uniqueConstraints = @UniqueConstraint(
        name = "ux_staff_payment_semester_user",
        columnNames = {"semester_code", "user_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StaffPayment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "semester_code", nullable = false, length = 10)
    private AdmissionSemester semester;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    public static StaffPayment of(AdmissionSemester semester, Long userId) {
        StaffPayment payment = new StaffPayment();
        payment.semester = semester;
        payment.userId = userId;
        return payment;
    }
}
