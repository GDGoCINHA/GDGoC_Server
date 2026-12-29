package inha.gdgoc.domain.recruit.form.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalTime;

/**
 * 하루를 나눈 시간 칸. 날짜는 모집 일정의 면접 기간을 따른다.
 *
 * @param end 이 시각에 끝난다. 하루의 끝은 24:00 으로 적는다
 */
public record RecruitTimeSlots(
    @NotNull @Pattern(regexp = TIME_PATTERN, message = "시각 형식이 올바르지 않습니다.") String start,
    @NotNull @Pattern(regexp = TIME_PATTERN, message = "시각 형식이 올바르지 않습니다.") String end,
    int minutes) {

    private static final String TIME_PATTERN = "^(([01]\\d|2[0-3]):[0-5]\\d|24:00)$";

    /** 칸을 남김없이 나눌 수 있는 설정인가. */
    public boolean dividesEvenly() {
        int length = minuteOfDay(end) - minuteOfDay(start);
        return minutes >= 10 && minutes <= 120 && length > 0 && length % minutes == 0;
    }

    /** {@code time} 에 시작하는 칸이 있는가. */
    public boolean hasSlotAt(LocalTime time) {
        int offset = time.getHour() * 60 + time.getMinute() - minuteOfDay(start);
        return offset >= 0 && offset < minuteOfDay(end) - minuteOfDay(start) && offset % minutes == 0
            && time.getSecond() == 0 && time.getNano() == 0;
    }

    private static int minuteOfDay(String time) {
        return Integer.parseInt(time.substring(0, 2)) * 60 + Integer.parseInt(time.substring(3));
    }
}
