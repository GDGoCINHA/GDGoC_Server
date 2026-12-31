---
paths:
  - "**/*Test.java"
  - "**/src/test/**"
  - ".github/workflows/**"
---

# 테스트·CI 를 건드릴 때

## CI 결과는 믿어도 된다. 단 포맷은 보지 않는다

`.github/workflows/ci.yml` 의 빌드·테스트 스텝은 `gradlew` 의 종료 코드를 그대로 쓴다. 초록불이면 컴파일과 테스트가 통과한 것이다.

**`spotlessCheck` 는 빠져 있다**(`-x spotlessCheck`). 기존 파일 다수가 위반 상태라 켜면 모든 PR 이 실패한다(2026-12-31 에도 실패). 포맷 위반은 리뷰어가 잡는다. 제외할 때 이유였던 게시판 브랜치들은 이미 `develop` 에 있으므로, 전체를 정리하고 다시 켤 수 있다.

**검증 명령을 파이프로 감싸지 마라.** `cmd | tee log` 나 `cmd | tail` 은 종료 코드를 가려 실패를 성공으로 보이게 한다. 이 CI 가 `gradlew test | tee test.log` 로 돌던 2026-02 부터 8월까지, 테스트가 컴파일조차 안 되는데도 매번 "✅ Test 성공" 이 찍혔다.

## 실패가 나오면 내가 만든 것인지 먼저 확인하라

> ⏱ **2026-12-31 실측: 886건 중 실패 0, 건너뜀 2.** 건너뛴 2건은 PostgreSQL 이 필요한 `DatabaseSchemaTest` 다.

**`./gradlew test`만 실행하면 `UP-TO-DATE`로 건너뛰고 캐시된 결과를 보여준다.** 현재 상태를 실제로 알려면 `./gradlew cleanTest test`를 쓴다.

## 시각은 `Clock` 으로 주입받는다

모집 마감일이 코드에 박혀 있어, 날짜가 지나자 테스트가 깨지고 운영 API 도 2026-03-14 부터 5개월간 막혀 있었다. 지금 운영진 모집 기간은 설정(`app.recruit.core.open-at`·`close-at`)에서 받고 대시보드에서 정한 기간이 있으면 그것을 쓴다. 서비스에서 `Instant.now()` 를 직접 부르지 않는다.

## 버그 수정은 재현 테스트를 먼저 쓴다

실패를 확인한 뒤에 고친다. 순서를 뒤집으면 무엇을 고쳤는지 증명할 수 없다.

## 명령어

```bash
./gradlew cleanTest test   # 테스트 (캐시를 건너뛰지 않으려면 cleanTest 를 붙인다)
./gradlew compileTestJava  # 테스트 컴파일만 확인
```
