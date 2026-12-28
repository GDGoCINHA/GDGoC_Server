package inha.gdgoc.domain.recruit.member.enums;

import java.util.Arrays;
import java.util.Optional;

/**
 * 지원 시점의 학기. {@link inha.gdgoc.domain.semester.service.CurrentSemesterService} 가 정한다.
 * 선언 순서가 곧 시간 순서다.
 *
 * <p><b>상수가 없으면 지원서 제출과 메모 발송이 런타임에 실패한다.</b> 실제로 Y26_2 가 빠져 있어
 * 2026-08 부터 그 상태였다. 미래 학기를 미리 채워 두는 이유다 — 해가 바뀌기 전에 이어서 추가한다.
 */
public enum AdmissionSemester {
    Y21_2, Y22_1, Y22_2, Y23_1, Y23_2, Y24_1, Y24_2, Y25_1, Y25_2, Y26_1,
    Y26_2, Y27_1, Y27_2, Y28_1, Y28_2, Y29_1, Y29_2;

    /** 화면과 운영진 모집 회차에서 쓰는 표기. 예: 2027-1 */
    public String label() {
        return "20" + name().substring(1).replace('_', '-');
    }

    public static Optional<AdmissionSemester> fromLabel(String label) {
        return Arrays.stream(values()).filter(semester -> semester.label().equals(label)).findFirst();
    }

    /** 다음 학기. 상수가 더 없으면 비어 있다. */
    public Optional<AdmissionSemester> next() {
        return ordinal() + 1 < values().length ? Optional.of(values()[ordinal() + 1]) : Optional.empty();
    }

    public boolean isBefore(AdmissionSemester other) {
        return compareTo(other) < 0;
    }
}
