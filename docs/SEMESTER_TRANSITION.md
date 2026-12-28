# 학기 전환 운영 절차

학기를 넘기면(예: `2026-2` → `2027-1`) 부원과 운영진을 GUEST로 돌리고, 지난 학기 명단을 보존하고, 새 학기를 연다. 대시보드에서 ORGANIZER 이상이 실행한다. **배포만으로는 아무도 강등되지 않는다.**

코드는 `domain/semester`의 `SemesterTransitionService`에 있다.

## 무엇이 바뀌나

| 대상 | 전환 후 |
|---|---|
| MEMBER·CORE·LEAD | GUEST, 팀 비움 |
| 새 학기 운영진 합격자 | CORE |
| 전환할 때 LEAD로 지정한 사람 | LEAD |
| ORGANIZER·ADMIN | 그대로 |
| 지난 학기 명단 | `semester_roster`에 값을 복사. 프로필을 고치거나 계정을 지워도 변하지 않음 |
| 소모임 기수 | 열린 기수를 닫고 `2027-1학기`를 새로 엶 |

지난 학기 지원서·소모임·출석은 지우지 않는다. 운영진만 읽을 수 있고 아무도 고칠 수 없다.

## 순서

1. 새 학기 운영진 합격 처리를 마친다.
2. 지난 학기 소모임 완주를 확정한다. 전환 뒤에는 바꿀 수 없다.
3. DB를 백업한다.
4. 전환 화면에서 LEAD를 지정하고 미리보기를 확인한 뒤 실행한다.
5. 부원 모집 기간을 연다. **전환보다 먼저 열면 지원서가 지난 학기로 저장된다.**

## 이전 역할을 모르는 합격자

합격 전 역할을 기록하기 전에 합격한 사람은 미리보기에서 이전 역할이 비어 있다. 그대로 전환하면 지난 학기 명단에 CORE로 남는다. 지난 학기에 활동하지 않은 사람이라면 전환 전에 채운다.

```sql
-- 확인
SELECT a.id, a.name, a.team, u.user_role
FROM core_recruit_applications a JOIN users u ON u.id = a.user_id
WHERE a.session = '2027-1' AND a.result_status = 'ACCEPTED' AND a.role_before IS NULL;

-- 지난 학기에 활동하지 않았으면 GUEST, 부원이었으면 MEMBER
UPDATE core_recruit_applications SET role_before = 'GUEST', team_before = NULL WHERE id = :id;
```

## 되돌리기

버튼은 없다. **전환 직후, 새 학기 활동이 생기기 전에만** 아래 SQL로 되돌린다. 이미 활동이 있으면 백업과 대조해 개별로 고친다.

먼저 새 학기 활동이 없는지 확인한다. 모두 0이어야 한다.

```sql
SELECT (SELECT count(*) FROM recruit_member WHERE admission_semester = 'Y27_1' AND is_payed) AS paid,
       (SELECT count(*) FROM meetings WHERE semester_code = 'Y27_1') AS meetings,
       (SELECT count(*) FROM club c JOIN club_term t ON t.id = c.term_id WHERE t.name = '2027-1학기') AS clubs;
```

```sql
BEGIN;

CREATE TEMP TABLE accepted ON COMMIT DROP AS
SELECT DISTINCT user_id FROM core_recruit_applications
WHERE session = '2027-1' AND result_status = 'ACCEPTED';

-- 1. 명단에 없는데 LEAD 로 지정된 사람. 명단이 있어야 가려낼 수 있어 먼저 한다.
UPDATE users u
SET user_role = CASE WHEN u.id IN (SELECT user_id FROM accepted) THEN 'CORE' ELSE 'GUEST' END,
    team = CASE WHEN u.id IN (SELECT user_id FROM accepted) THEN u.team END
WHERE u.user_role = 'LEAD'
  AND NOT EXISTS (SELECT 1 FROM semester_roster r WHERE r.semester_code = 'Y26_2' AND r.user_id = u.id);

-- 2. 명단의 역할과 팀으로 되돌린다. 합격자는 전환 전에도 CORE 이상이었다.
--    전환 뒤 직접 역할을 바꾼 사람은 건드리지 않는다.
UPDATE users u
SET user_role = CASE WHEN u.id IN (SELECT user_id FROM accepted) AND r.role IN ('GUEST', 'MEMBER')
                     THEN 'CORE' ELSE r.role END,
    team = CASE WHEN u.id IN (SELECT user_id FROM accepted) THEN u.team ELSE r.team END
FROM semester_roster r
WHERE r.semester_code = 'Y26_2' AND r.user_id = u.id AND u.user_role = r.role_after;

-- 3. 이 전환에서 닫은 기수를 다시 열고 새로 만든 기수를 지운다.
--    새 기수를 전환 전에 미리 만들어 두었다면 DELETE 는 건너뛴다.
UPDATE club_term SET closed_at = NULL
WHERE closed_at = (SELECT closed_at FROM semester WHERE code = 'Y26_2');
DELETE FROM club_term WHERE name = '2027-1학기';

-- 4. 학기를 되돌린다. ACTIVE 는 하나뿐이라 새 학기를 먼저 지운다.
DELETE FROM semester WHERE code = 'Y27_1';
UPDATE semester SET status = 'ACTIVE', closed_at = NULL, closed_by = NULL WHERE code = 'Y26_2';

-- 5. 다시 전환할 때 명단을 새로 남기도록 비운다.
DELETE FROM semester_roster WHERE semester_code = 'Y26_2';

-- 역할별 인원을 백업과 대조하고 맞으면 COMMIT, 아니면 ROLLBACK.
SELECT user_role, count(*) FROM users GROUP BY user_role;
```

회비를 냈지만 아직 로그인하지 않아 GUEST였던 계정은 MEMBER로 되돌아온다. 전환 전이라도 다음 로그인 때 MEMBER가 되는 사람이다.

## 전환 기능 배포 전 코드로 롤백할 때

스키마는 남으므로 이전 코드가 모르는 필수 컬럼의 제약을 푼다. 풀지 않으면 출석 날짜 추가와 모집 알림 신청이 실패한다.

```sql
ALTER TABLE meetings ALTER COLUMN semester_code DROP NOT NULL;
ALTER TABLE recruit_member_memo ALTER COLUMN semester DROP NOT NULL;
```

다시 배포하기 전에 비어 있는 값을 채우고 `SET NOT NULL`로 되돌린다.
