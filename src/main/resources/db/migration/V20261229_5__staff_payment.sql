-- 부원 지원서가 없는 운영진의 학기별 회비 납부. 행이 있으면 납부, 없으면 미납이다.
-- 부원은 recruit_member.is_payed 를 그대로 쓴다. 기존 데이터는 바꾸지 않는다.
CREATE TABLE staff_payment (
    id            BIGSERIAL   PRIMARY KEY,
    semester_code VARCHAR(10) NOT NULL REFERENCES semester(code),
    user_id       BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ux_staff_payment_semester_user UNIQUE (semester_code, user_id)
);

CREATE INDEX idx_staff_payment_user ON staff_payment (user_id);
