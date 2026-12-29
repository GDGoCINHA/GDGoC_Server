package inha.gdgoc.domain.recruit.form.dto.response;

import inha.gdgoc.domain.recruit.form.dto.RecruitTeamFormPayload;
import inha.gdgoc.domain.user.enums.TeamType;

/** 한 팀의 질문. 판 번호는 팀마다 따로 센다. */
public record RecruitTeamFormResponse(TeamType team, int revision, RecruitTeamFormPayload content) {}
