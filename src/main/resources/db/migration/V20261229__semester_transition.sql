-- 학기를 날짜가 아니라 운영진이 전환하는 값으로 둔다. 지난 학기 명단은 값을 복사해 보존한다.
--
-- 이 마이그레이션은 아무도 강등하지 않는다. 강등은 대시보드에서 전환을 실행할 때만 일어난다.
-- 기존 행은 지우지 않고 새 컬럼만 채운다.

-- 학기. ACTIVE 는 항상 하나다. code 는 recruit_member.admission_semester 와 같은 형식이다.
CREATE TABLE semester (
    code       VARCHAR(10)  PRIMARY KEY,
    status     VARCHAR(10)  NOT NULL,
    started_at TIMESTAMPTZ  NOT NULL,
    closed_at  TIMESTAMPTZ,
    closed_by  BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_semester_status CHECK (status IN ('ACTIVE', 'CLOSED')),
    CONSTRAINT chk_semester_closed_at CHECK ((status = 'CLOSED') = (closed_at IS NOT NULL))
);

CREATE UNIQUE INDEX ux_semester_active ON semester (status) WHERE status = 'ACTIVE';

INSERT INTO semester (code, status, started_at)
VALUES ('Y26_2', 'ACTIVE', TIMESTAMPTZ '2026-08-01 00:00:00+09');

-- 학기가 끝날 때의 명단. 이후 프로필을 고치거나 계정을 지워도 변하지 않아야 하므로 값을 복사하고,
-- user_id·recruit_member_id 에는 일부러 외래 키를 걸지 않는다.
CREATE TABLE semester_roster (
    id                BIGSERIAL    PRIMARY KEY,
    semester_code     VARCHAR(10)  NOT NULL REFERENCES semester(code),
    user_id           BIGINT,
    recruit_member_id BIGINT,
    name              VARCHAR(255) NOT NULL,
    student_id        VARCHAR(255) NOT NULL,
    major             VARCHAR(255) NOT NULL,
    phone_number      VARCHAR(255) NOT NULL,
    email             VARCHAR(255) NOT NULL,
    role              VARCHAR(32)  NOT NULL,
    team              VARCHAR(32),
    is_payed          BOOLEAN      NOT NULL,
    role_after        VARCHAR(32),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- user_id 가 비어 있는 행(계정이 없는 납부자)은 여러 개일 수 있다.
CREATE UNIQUE INDEX ux_semester_roster_semester_user ON semester_roster (semester_code, user_id);
CREATE INDEX idx_semester_roster_user ON semester_roster (user_id);

-- 닫힌 기수의 소모임은 운영진만 읽을 수 있다. 지금 있는 기수는 모두 열려 있다.
ALTER TABLE club_term ADD COLUMN closed_at TIMESTAMPTZ;

-- 출석 날짜의 학기. SemesterCalculator 와 같은 기준이다(1월은 전년도 2학기, 2~7월은 1학기, 8~12월은 2학기).
ALTER TABLE meetings ADD COLUMN semester_code VARCHAR(10);

UPDATE meetings
SET semester_code = CASE
    WHEN EXTRACT(MONTH FROM meeting_date) = 1  THEN 'Y' || TO_CHAR(meeting_date - INTERVAL '1 year', 'YY') || '_2'
    WHEN EXTRACT(MONTH FROM meeting_date) <= 7 THEN 'Y' || TO_CHAR(meeting_date, 'YY') || '_1'
    ELSE 'Y' || TO_CHAR(meeting_date, 'YY') || '_2'
END;

-- 날짜는 직접 입력한 값이라 잘못된 연도가 있을 수 있다. 서버가 아는 학기 범위 밖이면 양 끝으로 맞춘다.
UPDATE meetings SET semester_code = 'Y21_2' WHERE semester_code COLLATE "C" < 'Y21_2';
UPDATE meetings SET semester_code = 'Y26_2' WHERE semester_code COLLATE "C" > 'Y26_2';

ALTER TABLE meetings ALTER COLUMN semester_code SET NOT NULL;
CREATE INDEX idx_meetings_semester ON meetings (semester_code);

-- 모집 알림 신청이 어느 학기 모집에 대한 것인지. 12~1월 신청은 1학기, 6~7월 신청은 2학기 모집을 기다리는 것이다.
ALTER TABLE recruit_member_memo ADD COLUMN semester VARCHAR(10);

UPDATE recruit_member_memo
SET semester = CASE
    WHEN EXTRACT(MONTH FROM created_at AT TIME ZONE 'Asia/Seoul') = 12
        THEN 'Y' || TO_CHAR((created_at AT TIME ZONE 'Asia/Seoul') + INTERVAL '1 year', 'YY') || '_1'
    WHEN EXTRACT(MONTH FROM created_at AT TIME ZONE 'Asia/Seoul') <= 5
        THEN 'Y' || TO_CHAR(created_at AT TIME ZONE 'Asia/Seoul', 'YY') || '_1'
    ELSE 'Y' || TO_CHAR(created_at AT TIME ZONE 'Asia/Seoul', 'YY') || '_2'
END;

ALTER TABLE recruit_member_memo ALTER COLUMN semester SET NOT NULL;
CREATE INDEX idx_recruit_member_memo_semester ON recruit_member_memo (semester);
