package inha.gdgoc.domain.club.completion.dto.response;

import inha.gdgoc.domain.club.club.entity.Club;

/** 완주한 소모임. 지난 학기 소모임은 운영진만 열람하므로 본인에게도 이름과 기수만 준다. */
public record CompletedClubResponse(String name, String termName) {

  public static CompletedClubResponse from(Club club) {
    return new CompletedClubResponse(club.getName(), club.getTerm().getName());
  }
}
