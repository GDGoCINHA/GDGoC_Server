package inha.gdgoc.domain.recruit.member.alert.entity;

import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertMailStatus;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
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
import java.time.Duration;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "recruit_member_alert_mail",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_recruit_member_alert_mail_semester_type_email",
                columnNames = {"semester", "alert_type", "email"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class RecruitMemberAlertMail extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "semester", nullable = false, length = 16)
    private AdmissionSemester semester;

    @Enumerated(EnumType.STRING)
    @Column(name = "alert_type", nullable = false, length = 30)
    private RecruitMemberAlertType alertType;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "subject", nullable = false, length = 200)
    private String subject;

    @Column(name = "body", nullable = false, length = 5000)
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RecruitMemberAlertMailStatus status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "sent_at")
    private Instant sentAt;

    public void markSent(Instant now) {
        this.status = RecruitMemberAlertMailStatus.SENT;
        this.sentAt = now;
        this.nextAttemptAt = now;
        this.lastError = null;
    }

    public void markFailed(Instant now, int maxAttempts, Duration retryDelay, String errorMessage) {
        this.attemptCount += 1;
        this.lastError = errorMessage;

        if (this.attemptCount >= maxAttempts) {
            this.status = RecruitMemberAlertMailStatus.FAILED;
            this.nextAttemptAt = now;
            return;
        }

        this.status = RecruitMemberAlertMailStatus.PENDING;
        this.nextAttemptAt = now.plus(retryDelay);
    }

    public void retry(Instant now) {
        this.status = RecruitMemberAlertMailStatus.PENDING;
        this.attemptCount = 0;
        this.nextAttemptAt = now;
    }
}
