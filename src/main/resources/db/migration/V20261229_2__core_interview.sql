-- 운영진 지원은 서류를 통과하면 면접을 본다. 서류 통과 시각이 있으면 불합격도 「최종 불합격」이다.
ALTER TABLE core_recruit_applications
    ADD COLUMN document_passed_at TIMESTAMPTZ,
    ADD COLUMN document_passed_by BIGINT,
    ADD COLUMN document_note      TEXT,
    ADD COLUMN interview_at       TIMESTAMPTZ,
    ADD COLUMN interview_location VARCHAR(200),
    ADD COLUMN interview_notice   VARCHAR(500);

-- 지원자마다 정하는 면접관과 그 투표. 이름은 계정이 지워져도 남도록 복사한다.
CREATE TABLE core_recruit_interviewer (
    id             BIGSERIAL    PRIMARY KEY,
    application_id BIGINT       NOT NULL REFERENCES core_recruit_applications(id) ON DELETE CASCADE,
    user_id        BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    user_name      VARCHAR(255) NOT NULL,
    substitute     BOOLEAN      NOT NULL DEFAULT FALSE,
    vote           VARCHAR(16),
    vote_comment   VARCHAR(1000),
    voted_at       TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_core_recruit_interviewer_application_user UNIQUE (application_id, user_id)
);

-- 서류 댓글, 면접 댓글, 면접 질문과 답변. question 은 질문과 답변에만 있다.
CREATE TABLE core_recruit_review_note (
    id             BIGSERIAL    PRIMARY KEY,
    application_id BIGINT       NOT NULL REFERENCES core_recruit_applications(id) ON DELETE CASCADE,
    kind           VARCHAR(32)  NOT NULL,
    question       VARCHAR(500),
    content        TEXT         NOT NULL,
    author_id      BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    author_name    VARCHAR(255) NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_core_recruit_review_note_application ON core_recruit_review_note (application_id);

-- 이 표는 Flyway 를 쓰기 전에 Hibernate 가 만들어, result_status 에 예전 네 값만 받는 제약이 있을 수 있다.
-- 서버마다 이름이 다를 수 있어 컬럼으로 찾아 지우고, INTERVIEW 를 더한 제약을 새로 건다.
DO $$
DECLARE
    old_constraint TEXT;
BEGIN
    FOR old_constraint IN
        SELECT con.conname
        FROM pg_constraint con
        JOIN pg_attribute att ON att.attrelid = con.conrelid AND att.attnum = ANY (con.conkey)
        WHERE con.conrelid = 'core_recruit_applications'::regclass
          AND con.contype = 'c'
          AND att.attname = 'result_status'
    LOOP
        EXECUTE format('ALTER TABLE core_recruit_applications DROP CONSTRAINT %I', old_constraint);
    END LOOP;
END $$;

ALTER TABLE core_recruit_applications
    ADD CONSTRAINT chk_core_recruit_applications_result_status
    CHECK (result_status IN ('SUBMITTED', 'IN_REVIEW', 'INTERVIEW', 'ACCEPTED', 'REJECTED'));
