-- 운영진이 한 일의 기록. 계정이 바뀌거나 탈퇴해도 남도록 users 를 외래 키로 참조하지 않는다.
CREATE TABLE audit_log (
    id            BIGSERIAL    PRIMARY KEY,
    occurred_at   TIMESTAMPTZ  NOT NULL,
    actor_user_id BIGINT,
    actor_name    VARCHAR(255) NOT NULL,
    actor_role    VARCHAR(50),
    actor_team    VARCHAR(50),
    action        VARCHAR(100) NOT NULL,
    endpoint      VARCHAR(255) NOT NULL,
    target        VARCHAR(255),
    detail        TEXT,
    status        INTEGER      NOT NULL
);

CREATE INDEX idx_audit_log_occurred_at ON audit_log (occurred_at DESC, id DESC);

-- 추가만 된다. 고치거나 지우는 문장은 DB 가 거절한다.
CREATE FUNCTION reject_audit_log_change() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_log is append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER audit_log_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON audit_log
    FOR EACH STATEMENT EXECUTE FUNCTION reject_audit_log_change();
