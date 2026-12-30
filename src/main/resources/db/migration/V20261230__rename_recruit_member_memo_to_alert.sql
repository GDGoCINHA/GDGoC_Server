-- memo 를 모집 알림(alert)으로 바꾼다. 신청은 recruit_member_alert, 발송은 recruit_member_alert_mail 이다.
ALTER TABLE recruit_member_memo RENAME TO recruit_member_alert;
ALTER TABLE recruit_member_alert RENAME COLUMN freshman_memo_agreement TO alert_agreement;
ALTER SEQUENCE recruit_member_memo_id_seq RENAME TO recruit_member_alert_id_seq;
ALTER INDEX recruit_member_memo_pkey RENAME TO recruit_member_alert_pkey;
ALTER INDEX idx_recruit_member_memo_phone_number RENAME TO idx_recruit_member_alert_phone_number;
ALTER INDEX idx_recruit_member_memo_email_lower RENAME TO idx_recruit_member_alert_email_lower;
ALTER INDEX idx_recruit_member_memo_created_at RENAME TO idx_recruit_member_alert_created_at;
ALTER INDEX idx_recruit_member_memo_semester RENAME TO idx_recruit_member_alert_semester;

ALTER TABLE recruit_member_memo_notification RENAME TO recruit_member_alert_mail;
ALTER SEQUENCE recruit_member_memo_notification_id_seq RENAME TO recruit_member_alert_mail_id_seq;
ALTER INDEX recruit_member_memo_notification_pkey RENAME TO recruit_member_alert_mail_pkey;
ALTER INDEX idx_recruit_member_memo_notification_status_next_attempt
    RENAME TO idx_recruit_member_alert_mail_status_next_attempt;

-- 지금까지의 신청과 발송은 모두 학번 발급을 기다리는 신입생의 것이다.
ALTER TABLE recruit_member_alert ADD COLUMN alert_type VARCHAR(30) NOT NULL DEFAULT 'STUDENT_ID_ISSUED';
ALTER TABLE recruit_member_alert ALTER COLUMN alert_type DROP DEFAULT;
ALTER TABLE recruit_member_alert_mail ADD COLUMN alert_type VARCHAR(30) NOT NULL DEFAULT 'STUDENT_ID_ISSUED';
ALTER TABLE recruit_member_alert_mail ALTER COLUMN alert_type DROP DEFAULT;

-- 한 사람이 한 학기에 종류마다 한 통씩 받는다.
DROP INDEX uq_recruit_member_memo_notification_semester_email;
CREATE UNIQUE INDEX uq_recruit_member_alert_mail_semester_type_email
    ON recruit_member_alert_mail (semester, alert_type, email);

-- 종류별 신청 창구 표시 여부. 행이 없으면 열려 있다.
CREATE TABLE recruit_member_alert_setting (
    alert_type VARCHAR(30) PRIMARY KEY,
    enabled BOOLEAN NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
