-- 운영진 모집 회차를 날짜로 계산하지 않고 이 표의 값으로 정한다.
--
-- 27-1 운영진 모집은 2026년 12월에 시작했는데 회차를 날짜로 정해(7~12월은 YYYY-2) 지원서가
-- 2026-2 로 저장됐다. 해가 바뀌면 회차도 바뀌어 기존 지원 내역이 안 보이고 중복 지원이 열린다.
--
-- 행은 항상 하나다. 비어 있으면 서버가 예전처럼 날짜로 계산한다.
CREATE TABLE recruit_core_round (
    id         SMALLINT     PRIMARY KEY DEFAULT 1,
    session    VARCHAR(32)  NOT NULL,
    round      INTEGER      NOT NULL,
    updated_by BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_recruit_core_round_single CHECK (id = 1),
    CONSTRAINT chk_recruit_core_round_positive CHECK (round >= 1)
);

INSERT INTO recruit_core_round (id, session, round) VALUES (1, '2027-1', 1);

-- round       : 같은 회차 안의 1차·2차. 지금까지의 지원서는 모두 1차다.
-- role_before : 합격 처리 직전의 역할과 팀. 합격하면 바로 CORE 가 되므로, 남겨 두지 않으면
-- team_before   지난 학기 명단을 만들 때 원래 역할을 알 수 없다. 이미 합격한 행은 비어 있다.
ALTER TABLE core_recruit_applications
    ADD COLUMN round       INTEGER     NOT NULL DEFAULT 1,
    ADD COLUMN role_before VARCHAR(32),
    ADD COLUMN team_before VARCHAR(32);

ALTER TABLE core_recruit_applications
    ADD CONSTRAINT chk_core_recruit_applications_round CHECK (round >= 1);

-- 12월 이후 2026-2 로 접수된 지원서는 27-1 모집에 낸 것이다. 회차만 고치고 나머지는 그대로 둔다.
-- 사람마다 최신 1건만 옮기고, 이미 2027-1 지원서가 있는 사람은 건드리지 않는다.
UPDATE core_recruit_applications AS application
SET session = '2027-1'
FROM (
    SELECT DISTINCT ON (user_id) id, user_id
    FROM core_recruit_applications
    WHERE session = '2026-2'
      AND created_at >= TIMESTAMPTZ '2026-12-01 00:00:00+09'
    ORDER BY user_id, created_at DESC, id DESC
) AS latest
WHERE application.id = latest.id
  AND NOT EXISTS (
      SELECT 1
      FROM core_recruit_applications AS moved
      WHERE moved.user_id = latest.user_id
        AND moved.session = '2027-1'
  );

-- 차수마다 한 사람이 한 번만 지원한다. 과거 회차에는 중복이 있을 수 있어 2027-1 부터 적용한다.
CREATE UNIQUE INDEX ux_core_recruit_applications_user_session_round
    ON core_recruit_applications (user_id, session, round)
    WHERE session COLLATE "C" >= '2027-1';
