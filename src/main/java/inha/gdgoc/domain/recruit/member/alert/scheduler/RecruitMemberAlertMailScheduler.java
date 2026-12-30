package inha.gdgoc.domain.recruit.member.alert.scheduler;

import inha.gdgoc.domain.recruit.member.alert.service.RecruitMemberAlertMailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecruitMemberAlertMailScheduler {

    private final RecruitMemberAlertMailService alertMailService;

    @Scheduled(fixedDelayString = "${app.recruit.member.alert.mail.fixed-delay-ms:60000}")
    public void sendPending() {
        try {
            alertMailService.sendPending();
        } catch (Exception ex) {
            log.error("recruit-member-alert mail scheduler failed", ex);
        }
    }
}
