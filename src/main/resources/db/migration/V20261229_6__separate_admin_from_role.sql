-- ADMIN 을 직책(user_role)에서 떼어 낸다. 직책이 무엇이든 dev_role 이 ADMIN 이면 최고 권한이다.
-- 부여와 회수는 DB 에서만 한다: UPDATE users SET dev_role = 'ADMIN' WHERE id = ...;
ALTER TABLE users
    ADD COLUMN dev_role VARCHAR(20) NOT NULL DEFAULT 'GENERAL',
    ADD CONSTRAINT chk_users_dev_role CHECK (dev_role IN ('GENERAL', 'ADMIN'));

-- 지금 ADMIN 인 계정의 원래 직책은 어디에도 남아 있지 않다. 학기를 전환해도 유지되던 것과 같도록 ORGANIZER 로 둔다.
-- 실제 직책은 배포 뒤 ADMIN 이 유저 관리 화면에서 고친다.
UPDATE users SET dev_role = 'ADMIN', user_role = 'ORGANIZER' WHERE user_role = 'ADMIN';
UPDATE core_recruit_applications SET role_before = 'ORGANIZER' WHERE role_before = 'ADMIN';

-- 예전처럼 user_role 에 ADMIN 을 넣으면 조용히 섞이지 않고 실패한다.
ALTER TABLE users
    ADD CONSTRAINT chk_users_user_role_not_admin CHECK (user_role <> 'ADMIN');

-- 감사로그의 actor_role 도 이제 직책이다. 이미 남은 ADMIN 은 고치지 않는다(고칠 수 없는 표다).
ALTER TABLE audit_log
    ADD COLUMN actor_admin BOOLEAN NOT NULL DEFAULT FALSE;
