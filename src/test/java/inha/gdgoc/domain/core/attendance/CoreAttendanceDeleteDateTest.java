package inha.gdgoc.domain.core.attendance;

import static org.assertj.core.api.Assertions.assertThat;

import inha.gdgoc.domain.core.attendance.entity.AttendanceRecord;
import inha.gdgoc.domain.core.attendance.entity.Meeting;
import inha.gdgoc.domain.core.attendance.enums.AttendanceStatus;
import inha.gdgoc.domain.core.attendance.repository.AttendanceRecordRepository;
import inha.gdgoc.domain.core.attendance.repository.MeetingRepository;
import inha.gdgoc.domain.core.attendance.service.CoreAttendanceService;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.support.AccessTokens;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@Import(AccessTokens.class)
@Transactional
class CoreAttendanceDeleteDateTest {

  private static final LocalDate DATE = LocalDate.of(2099, 1, 5);
  private static final LocalDate OTHER_DATE = LocalDate.of(2099, 1, 6);

  @Autowired private CoreAttendanceService coreAttendanceService;
  @Autowired private MeetingRepository meetingRepository;
  @Autowired private AttendanceRecordRepository attendanceRecordRepository;
  @Autowired private CurrentSemesterService currentSemesterService;
  @Autowired private AccessTokens accounts;
  @Autowired private EntityManager entityManager;

  @Test
  void 출석을_기록한_날짜도_지울_수_있고_다른_날짜의_기록은_남는다() {
    User user = accounts.save(UserRole.CORE);
    AttendanceRecord deleted = record(DATE, user);
    AttendanceRecord kept = record(OTHER_DATE, user);
    entityManager.flush();
    entityManager.clear();

    coreAttendanceService.deleteDate(DATE.toString());
    entityManager.flush();
    entityManager.clear();

    assertThat(meetingRepository.findByMeetingDate(DATE)).isEmpty();
    assertThat(attendanceRecordRepository.existsById(deleted.getId())).isFalse();
    assertThat(attendanceRecordRepository.existsById(kept.getId())).isTrue();
  }

  private AttendanceRecord record(LocalDate date, User user) {
    Meeting meeting =
        meetingRepository.save(
            Meeting.builder().meetingDate(date).semester(currentSemesterService.current()).build());
    return attendanceRecordRepository.save(
        AttendanceRecord.builder()
            .meeting(meeting)
            .user(user)
            .status(AttendanceStatus.PRESENT)
            .build());
  }
}
