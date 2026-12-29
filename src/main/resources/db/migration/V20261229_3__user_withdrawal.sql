-- 탈퇴한 계정은 행을 지우지 않는다. 게시글·출석 같은 기록이 참조하므로 개인정보만 지우고 탈퇴 시각을 남긴다.
ALTER TABLE users
    ADD COLUMN withdrawn_at TIMESTAMPTZ;
