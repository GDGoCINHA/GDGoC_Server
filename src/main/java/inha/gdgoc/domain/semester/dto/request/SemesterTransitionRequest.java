package inha.gdgoc.domain.semester.dto.request;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.user.enums.TeamType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 학기 전환 요청.
 *
 * @param from 화면이 보고 있던 현재 학기. 서버와 다르면 이미 전환된 것이므로 거절한다.
 * @param to 넘어갈 학기
 * @param leads 새 학기 LEAD. 전환과 함께 적용한다.
 */
public record SemesterTransitionRequest(
    @NotNull AdmissionSemester from,
    @NotNull AdmissionSemester to,
    @NotNull @Size(max = 100) List<@NotNull @Valid Lead> leads) {

    public record Lead(@NotNull Long userId, @NotNull TeamType team) {
    }
}
