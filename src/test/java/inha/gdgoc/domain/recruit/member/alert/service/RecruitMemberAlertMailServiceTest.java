package inha.gdgoc.domain.recruit.member.alert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import inha.gdgoc.domain.auth.service.MailService;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlertMail;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertMailStatus;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertMailRepository;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class RecruitMemberAlertMailServiceTest {

    @Mock
    private RecruitMemberAlertMailRepository mailRepository;

    @Mock
    private MailService mailService;

    @Mock
    private CurrentSemesterService currentSemesterService;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Test
    void sendPending_marksSentAndFailed() {
        RecruitMemberAlertMailService service = new RecruitMemberAlertMailService(
                mailRepository,
                mailService,
                currentSemesterService,
                jdbcTemplate,
                3,
                100,
                "recruit@gdgocinha.com",
                "sender@test.com"
        );

        RecruitMemberAlertMail success = RecruitMemberAlertMail.builder()
                .id(1L)
                .semester(AdmissionSemester.Y26_1)
                .email("ok@test.com")
                .subject("s")
                .body("b")
                .status(RecruitMemberAlertMailStatus.PENDING)
                .attemptCount(0)
                .nextAttemptAt(Instant.now())
                .build();

        RecruitMemberAlertMail fail = RecruitMemberAlertMail.builder()
                .id(2L)
                .semester(AdmissionSemester.Y26_1)
                .email("fail@test.com")
                .subject("s")
                .body("b")
                .status(RecruitMemberAlertMailStatus.PENDING)
                .attemptCount(2)
                .nextAttemptAt(Instant.now())
                .build();

        when(mailRepository.findPendingBatchForUpdate(anyInt())).thenReturn(List.of(success, fail));
        // 성공 경로도 명시적으로 스텁한다. strict stubs 에서는 스텁이 걸린 메서드를
        // 인자가 안 맞는 채로 호출하면 PotentialStubbingProblem 이 던져지는데,
        // 서비스의 catch(Exception) 가 그것을 "메일 실패"로 삼켜 SENT 가 되지 않는다.
        doNothing()
                .when(mailService)
                .sendPlainMail(eq("ok@test.com"), anyString(), anyString(), anyString());
        doThrow(new RuntimeException("smtp error"))
                .when(mailService)
                .sendPlainMail(eq("fail@test.com"), anyString(), anyString(), anyString());

        service.sendPending();

        ArgumentCaptor<List<RecruitMemberAlertMail>> captor = ArgumentCaptor.forClass(List.class);
        verify(mailRepository).saveAll(captor.capture());

        List<RecruitMemberAlertMail> saved = captor.getValue();
        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).getStatus()).isEqualTo(RecruitMemberAlertMailStatus.SENT);
        assertThat(saved.get(0).getSentAt()).isNotNull();
        assertThat(saved.get(1).getStatus()).isEqualTo(RecruitMemberAlertMailStatus.FAILED);
        assertThat(saved.get(1).getAttemptCount()).isEqualTo(3);
        assertThat(saved.get(1).getLastError()).contains("smtp error");
    }
}
