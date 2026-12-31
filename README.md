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

GDGoC INHA 테크팀이 학기마다 이어서 만들고 있습니다.

| 학기 | LEAD | CORE |
| :---: | :---: | :--- |
| **2027-1** | <a href="https://github.com/Ruthgyeul"><img src="https://github.com/Ruthgyeul.png?size=96" width="48" height="48" alt="이재아" title="이재아" /></a> | <a href="https://github.com/wldnjs12"><img src="https://github.com/wldnjs12.png?size=96" width="48" height="48" alt="최지원" title="최지원" /></a> |
| **2026-2** | <a href="https://github.com/Mybread2"><img src="https://github.com/Mybread2.png?size=96" width="48" height="48" alt="차준호" title="차준호" /></a> | <a href="https://github.com/IM5K58"><img src="https://github.com/IM5K58.png?size=96" width="48" height="48" alt="오인겸" title="오인겸" /></a> <img src="https://raw.githubusercontent.com/GDGoCINHA/GDGoC_Web/develop/public/icons/app/icon-192.png" width="48" height="48" alt="김지현" title="김지현" /> <img src="https://raw.githubusercontent.com/GDGoCINHA/GDGoC_Web/develop/public/icons/app/icon-192.png" width="48" height="48" alt="채승우" title="채승우" /> <a href="https://github.com/wldnjs12"><img src="https://github.com/wldnjs12.png?size=96" width="48" height="48" alt="최지원" title="최지원" /></a> |
| **2026-1** | <a href="https://github.com/Mybread2"><img src="https://github.com/Mybread2.png?size=96" width="48" height="48" alt="차준호" title="차준호" /></a> | <a href="https://github.com/CSE-Shaco"><img src="https://github.com/CSE-Shaco.png?size=96" width="48" height="48" alt="김정민" title="김정민" /></a> <a href="https://github.com/smpringles24"><img src="https://github.com/smpringles24.png?size=96" width="48" height="48" alt="서상민" title="서상민" /></a> |
| **2025-2** | <a href="https://github.com/ThinkMuk"><img src="https://github.com/ThinkMuk.png?size=96" width="48" height="48" alt="강명묵" title="강명묵" /></a> | <a href="https://github.com/CSE-Shaco"><img src="https://github.com/CSE-Shaco.png?size=96" width="48" height="48" alt="김정민" title="김정민" /></a> <a href="https://github.com/pwc2002"><img src="https://github.com/pwc2002.png?size=96" width="48" height="48" alt="박우찬" title="박우찬" /></a> <a href="https://github.com/smpringles24"><img src="https://github.com/smpringles24.png?size=96" width="48" height="48" alt="서상민" title="서상민" /></a> <a href="https://github.com/xogh3198"><img src="https://github.com/xogh3198.png?size=96" width="48" height="48" alt="이태호" title="이태호" /></a> |
| **2025-1** | <a href="https://github.com/kaswhy"><img src="https://github.com/kaswhy.png?size=96" width="48" height="48" alt="김소연" title="김소연" /></a> | <a href="https://github.com/hangyeol0531"><img src="https://github.com/hangyeol0531.png?size=96" width="48" height="48" alt="정한결" title="정한결" /></a> <a href="https://github.com/pwc2002"><img src="https://github.com/pwc2002.png?size=96" width="48" height="48" alt="박우찬" title="박우찬" /></a> <a href="https://github.com/ThinkMuk"><img src="https://github.com/ThinkMuk.png?size=96" width="48" height="48" alt="강명묵" title="강명묵" /></a> <a href="https://github.com/Ruthgyeul"><img src="https://github.com/Ruthgyeul.png?size=96" width="48" height="48" alt="이재아" title="이재아" /></a> |
| **2024-2** | <a href="https://github.com/pwc2002"><img src="https://github.com/pwc2002.png?size=96" width="48" height="48" alt="박우찬" title="박우찬" /></a> | <a href="https://github.com/kaswhy"><img src="https://github.com/kaswhy.png?size=96" width="48" height="48" alt="김소연" title="김소연" /></a> <a href="https://github.com/hangyeol0531"><img src="https://github.com/hangyeol0531.png?size=96" width="48" height="48" alt="정한결" title="정한결" /></a> <a href="https://github.com/ThinkMuk"><img src="https://github.com/ThinkMuk.png?size=96" width="48" height="48" alt="강명묵" title="강명묵" /></a> |

## 기술 스택

Java 21 · Spring Boot 3.5 · Spring Data JPA · QueryDSL · PostgreSQL · Flyway · Redis · AWS S3

## 문서

- [아키텍처](docs/ARCHITECTURE.md)
- [설계 결정 기록](docs/ADR.md)
- [학기 전환](docs/SEMESTER_TRANSITION.md)

## 문의

- 이메일: [gdsc.inha@gmail.com](mailto:gdsc.inha@gmail.com)
