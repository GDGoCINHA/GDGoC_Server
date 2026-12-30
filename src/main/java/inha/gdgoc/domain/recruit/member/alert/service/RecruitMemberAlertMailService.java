package inha.gdgoc.domain.recruit.member.alert.service;

import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlertMail;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertMailRepository;
import inha.gdgoc.domain.auth.service.MailService;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 모집 알림 메일을 대기열에 넣고 보낸다.
 *
 * <p>학기와 종류는 항상 부르는 쪽이 정한다. 서버가 현재 학기로 정하면 학기를 전환하기 전에 보낼 때
 * 새 신청자가 빠지고 지난 모집 신청자에게 나간다.
 */
@Slf4j
@Service
public class RecruitMemberAlertMailService {

    /** 같은 이메일로 여러 번 신청해도 한 통만 보낸다. */
    private static final String RECIPIENTS_SQL = """
            SELECT DISTINCT semester, alert_type, LOWER(email) AS email
            FROM recruit_member_alert
            WHERE privacy_agreement = true
              AND alert_agreement = true
            """;

    private static final String STATS_SQL = """
            SELECT r.semester,
                   r.alert_type,
                   COUNT(*) AS requested,
                   COUNT(CASE WHEN m.id IS NULL THEN 1 END) AS unsent,
                   COUNT(CASE WHEN m.status = 'PENDING' THEN 1 END) AS pending,
                   COUNT(CASE WHEN m.status = 'SENT' THEN 1 END) AS sent,
                   COUNT(CASE WHEN m.status = 'FAILED' THEN 1 END) AS failed
            FROM (%s) r
            LEFT JOIN recruit_member_alert_mail m
              ON m.semester = r.semester AND m.alert_type = r.alert_type AND m.email = r.email
            GROUP BY r.semester, r.alert_type
            ORDER BY r.semester DESC, r.alert_type
            """.formatted(RECIPIENTS_SQL);

    private static final String ENQUEUE_SQL = """
            INSERT INTO recruit_member_alert_mail
                (semester, alert_type, email, subject, body,
                 status, attempt_count, next_attempt_at, created_at, updated_at)
            SELECT r.semester, r.alert_type, r.email, ?, ?, 'PENDING', 0, NOW(), NOW(), NOW()
            FROM (%s) r
            WHERE r.semester = ?
              AND r.alert_type = ?
            ON CONFLICT DO NOTHING
            """.formatted(RECIPIENTS_SQL);

    private final RecruitMemberAlertMailRepository mailRepository;
    private final MailService mailService;
    private final CurrentSemesterService currentSemesterService;
    private final JdbcTemplate jdbcTemplate;
    private final int maxAttempts;
    private final int batchSize;
    private final String recruitFrom;
    private final String defaultSender;

    public RecruitMemberAlertMailService(
            RecruitMemberAlertMailRepository mailRepository,
            MailService mailService,
            CurrentSemesterService currentSemesterService,
            JdbcTemplate jdbcTemplate,
            @Value("${app.recruit.member.alert.mail.max-attempts:3}") int maxAttempts,
            @Value("${app.recruit.member.alert.mail.batch-size:100}") int batchSize,
            @Value("${app.mail.recruit-from:}") String recruitFrom,
            @Value("${spring.mail.username}") String defaultSender
    ) {
        this.mailRepository = mailRepository;
        this.mailService = mailService;
        this.currentSemesterService = currentSemesterService;
        this.jdbcTemplate = jdbcTemplate;
        this.maxAttempts = maxAttempts;
        this.batchSize = batchSize;
        this.recruitFrom = recruitFrom;
        this.defaultSender = defaultSender;
    }

    /** 신청이 한 건이라도 있는 학기·종류의 현황. 최근 학기부터 준다. */
    @Transactional(readOnly = true)
    public List<RecruitMemberAlertMailStats> stats() {
        return jdbcTemplate.query(STATS_SQL, (row, index) -> new RecruitMemberAlertMailStats(
                AdmissionSemester.valueOf(row.getString("semester")),
                RecruitMemberAlertType.valueOf(row.getString("alert_type")),
                row.getInt("requested"),
                row.getInt("unsent"),
                row.getInt("pending"),
                row.getInt("sent"),
                row.getInt("failed")));
    }

    /** 그 학기에 보낸 문구가 있으면 그것을, 없으면 기본 문구를 준다. */
    @Transactional(readOnly = true)
    public RecruitMemberAlertMailTemplate template(AdmissionSemester semester, RecruitMemberAlertType alertType) {
        return mailRepository.findTopBySemesterAndAlertTypeOrderByCreatedAtDesc(semester, alertType)
                .map(mail -> new RecruitMemberAlertMailTemplate(mail.getSubject(), mail.getBody()))
                .orElseGet(() -> RecruitMemberAlertMailTemplate.of(alertType, semester));
    }

    /** 아직 대기열에 없는 신청자만 넣고 그 수를 돌려준다. */
    @Transactional
    public int enqueue(AdmissionSemester semester, RecruitMemberAlertType alertType, String subject, String body) {
        currentSemesterService.requireOpen(semester);
        int enqueued = jdbcTemplate.update(
                ENQUEUE_SQL, subject.trim(), body.trim(), semester.name(), alertType.name());
        log.info("recruit-member-alert enqueue done. semester={}, alertType={}, enqueued={}",
                semester, alertType, enqueued);
        return enqueued;
    }

    @Transactional
    public int retryFailed(AdmissionSemester semester, RecruitMemberAlertType alertType) {
        currentSemesterService.requireOpen(semester);
        return mailRepository.retryFailed(semester, alertType, Instant.now());
    }

    @Transactional
    public void sendPending() {
        List<RecruitMemberAlertMail> mails = mailRepository.findPendingBatchForUpdate(batchSize);
        if (mails.isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        String effectiveFrom = recruitFrom == null || recruitFrom.isBlank() ? defaultSender : recruitFrom;
        for (RecruitMemberAlertMail mail : mails) {
            try {
                mailService.sendPlainMail(
                        mail.getEmail(),
                        mail.getSubject(),
                        mail.getBody(),
                        effectiveFrom
                );
                mail.markSent(now);
            } catch (Exception ex) {
                int nextAttemptCount = mail.getAttemptCount() + 1;
                mail.markFailed(
                        now,
                        maxAttempts,
                        retryDelay(nextAttemptCount),
                        compactErrorMessage(ex)
                );
                log.warn(
                        "recruit-member-alert send failed. id={}, email={}, attempt={}/{}, error={}",
                        mail.getId(),
                        mail.getEmail(),
                        nextAttemptCount,
                        maxAttempts,
                        ex.getMessage()
                );
            }
        }

        mailRepository.saveAll(mails);
    }

    private Duration retryDelay(int attemptCount) {
        return switch (attemptCount) {
            case 1 -> Duration.ofMinutes(1);
            case 2 -> Duration.ofMinutes(5);
            default -> Duration.ofMinutes(30);
        };
    }

    private String compactErrorMessage(Exception ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            return ex.getClass().getSimpleName();
        }
        return message.length() > 1000 ? message.substring(0, 1000) : message;
    }
}
