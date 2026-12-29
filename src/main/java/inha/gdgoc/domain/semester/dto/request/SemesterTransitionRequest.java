package inha.gdgoc.domain.semester.dto.request;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 학기 전환 요청.
 *
 * @param from 화면이 보고 있던 현재 학기. 서버와 다르면 이미 전환된 것이므로 거절한다.
 * @param to 넘어갈 학기
 * @param staff 새 학기 CORE·LEAD 로 지정할 사람. 합격자를 지정하면 지정한 역할과 팀이 우선한다.
 * @param previousRoles 합격 전 역할이 기록되지 않은 합격자의 지난 학기 역할. 명단에 이 역할로 남는다.
 */
public record SemesterTransitionRequest(
    @NotNull AdmissionSemester from,
    @NotNull AdmissionSemester to,
    @NotNull @Size(max = 200) List<@NotNull @Valid Staff> staff,
    @NotNull @Size(max = 200) List<@NotNull @Valid PreviousRole> previousRoles) {

    public record Staff(@NotNull Long userId, @NotNull UserRole role, @NotNull TeamType team) {
    }

    /** @param role GUEST 면 지난 학기에 활동하지 않은 사람이라 명단에 남지 않는다. */
    public record PreviousRole(@NotNull Long userId, @NotNull UserRole role) {
    }
}
