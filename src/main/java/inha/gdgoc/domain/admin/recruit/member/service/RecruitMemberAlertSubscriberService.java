package inha.gdgoc.domain.admin.recruit.member.service;

import inha.gdgoc.domain.admin.recruit.member.dto.response.RecruitMemberAlertSubscriberResponse;
import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlert;
import inha.gdgoc.domain.recruit.member.alert.entity.RecruitMemberAlertMail;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertMailStatus;
import inha.gdgoc.domain.recruit.member.alert.enums.RecruitMemberAlertType;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertMailRepository;
import inha.gdgoc.domain.recruit.member.alert.repository.RecruitMemberAlertRepository;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.global.audit.AuditDetail;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 모집 알림 신청자를 조회하고 지운다.
 *
 * <p>발송 기록에도 이메일이 남으므로 함께 지운다. 아직 나가지 않은 메일도 취소된다. 보유 기간이 끝난
 * 개인정보를 파기하는 수단이라 지난 학기 신청자도 지울 수 있다.
 */
@Service
@RequiredArgsConstructor
public class RecruitMemberAlertSubscriberService {

    private final RecruitMemberAlertRepository alertRepository;
    private final RecruitMemberAlertMailRepository mailRepository;

    @Transactional(readOnly = true)
    public Page<RecruitMemberAlertSubscriberResponse> search(
            AdmissionSemester semester, RecruitMemberAlertType alertType, Pageable pageable) {
        Page<RecruitMemberAlert> alerts =
                alertRepository.findBySemesterAndAlertTypeOrderByIdDesc(semester, alertType, pageable);
        List<String> emails = alerts.stream().map(RecruitMemberAlert::getEmail).distinct().toList();
        Map<String, RecruitMemberAlertMailStatus> statuses = mailRepository
                .findBySemesterAndAlertTypeAndEmailIn(semester, alertType, emails).stream()
                .collect(Collectors.toMap(RecruitMemberAlertMail::getEmail, RecruitMemberAlertMail::getStatus));

        return alerts.map(alert ->
                RecruitMemberAlertSubscriberResponse.of(alert, statuses.get(alert.getEmail())));
    }

    @Transactional
    public int deleteByIds(List<Long> ids) {
        List<RecruitMemberAlert> alerts = alertRepository.findAllById(ids);
        alertRepository.deleteAllInBatch(alerts);
        alerts.forEach(this::deleteMailIfNoSubscriberLeft);
        AuditDetail.put("삭제한 신청", alerts.size());
        return alerts.size();
    }

    @Transactional
    public int deleteAll(AdmissionSemester semester, RecruitMemberAlertType alertType) {
        int deleted = alertRepository.deleteAllBySemesterAndAlertType(semester, alertType);
        mailRepository.deleteAllBySemesterAndAlertType(semester, alertType);
        AuditDetail.put("삭제한 신청", semester.label() + " " + alertType + " " + deleted);
        return deleted;
    }

    /** 전화번호가 다른 두 신청이 같은 이메일을 쓸 수 있다. 남은 신청이 있으면 발송 기록을 둔다. */
    private void deleteMailIfNoSubscriberLeft(RecruitMemberAlert alert) {
        if (!alertRepository.existsBySemesterAndAlertTypeAndEmail(
                alert.getSemester(), alert.getAlertType(), alert.getEmail())) {
            mailRepository.deleteBySemesterAndAlertTypeAndEmail(
                    alert.getSemester(), alert.getAlertType(), alert.getEmail());
        }
    }
}
