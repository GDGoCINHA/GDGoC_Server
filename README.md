# GDGoC INHA Server

**인하대학교 GDGoC 공식 웹사이트의 백엔드 API 서버입니다.**

[웹사이트](https://gdgocinha.com) · [프론트엔드 레포](https://github.com/GDGoCINHA/GDGoC_Web)

## GDGoC INHA는

인하대학교의 Google 개발자 커뮤니티입니다. Google Developer Groups on Campus(GDGoC)는 Google이 대학생 개발자의 성장을 위해 지원하는 대학 거점형 커뮤니티입니다.

이 서버는 부원 모집부터 게시판, 소모임, 행사까지 동아리 운영에 필요한 기능을 웹사이트에 제공합니다.

## 주요 기능

| 기능   | 내용                                      |
| ------ | ----------------------------------------- |
| 회원   | Google 로그인, 역할과 팀에 따른 권한 관리 |
| 모집   | 부원·운영진 지원, 모집 알림               |
| 게시판 | 공지, 자유 게시판, 행사                   |
| 행사   | 참가 신청, QR 체크인                      |
| 소모임 | 개설 승인, 활동 기록, 출석, 완주 관리     |
| 운영   | 학기 전환, 지난 학기 명단, 감사 로그      |

## 만든 사람들

학기마다 GDGoC INHA 부원들이 이어서 만들고 있습니다.

| 학기       | 기여자                                                                                                                                                                                                             |
| ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **2026-2** | [@12243994](https://github.com/12243994) · [@IM5K58](https://github.com/IM5K58) · [@Mybread2](https://github.com/Mybread2) · [@Ruthgyeul](https://github.com/Ruthgyeul) · [@wldnjs12](https://github.com/wldnjs12) |
| **2026-1** | [@CSE-Shaco](https://github.com/CSE-Shaco) · [@Mybread2](https://github.com/Mybread2) · [@smpringles24](https://github.com/smpringles24)                                                                           |
| **2025-2** | [@CSE-Shaco](https://github.com/CSE-Shaco) · [@kaswhy](https://github.com/kaswhy) · [@pwc2002](https://github.com/pwc2002) · [@xogh3198](https://github.com/xogh3198)                                              |
| **2025-1** | [@hangyeol0531](https://github.com/hangyeol0531) · [@kaswhy](https://github.com/kaswhy) · [@pwc2002](https://github.com/pwc2002) · [@Ruthgyeul](https://github.com/Ruthgyeul)                                      |
| **2024-2** | [@hangyeol0531](https://github.com/hangyeol0531) · [@kaswhy](https://github.com/kaswhy)                                                                                                                            |

<sub>`develop` 브랜치의 커밋 날짜 기준이며 이름은 알파벳순입니다. 1학기는 3~8월, 2학기는 9월~이듬해 2월로 나눴습니다. 전체 목록은 [Contributors](https://github.com/GDGoCINHA/GDGoC_Server/graphs/contributors)에서 볼 수 있습니다.</sub>

## 기술 스택

Java 21 · Spring Boot 3.5 · Spring Data JPA · QueryDSL · PostgreSQL · Flyway · Redis · AWS S3

## 시작하기

Java 21, PostgreSQL, Redis가 필요합니다. 환경변수(`.env`)는 팀에서 받습니다. 새 DB라면 `database_schema.sql`을 먼저 실행하세요. 이후 변경분은 서버가 뜰 때 Flyway가 적용합니다.

```bash
./gradlew bootRun
```

## 문서

- [아키텍처](docs/ARCHITECTURE.md)
- [설계 결정 기록](docs/ADR.md)
- [학기 전환](docs/SEMESTER_TRANSITION.md)
- [개발 규칙과 주의할 점](CLAUDE.md)

## 문의

- 이메일: [gdsc.inha@gmail.com](mailto:gdsc.inha@gmail.com)
- 카카오톡: [오픈채팅](https://open.kakao.com/o/s2OqrcIi)
