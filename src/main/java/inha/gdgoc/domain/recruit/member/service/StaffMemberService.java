package inha.gdgoc.domain.recruit.member.service;

import static inha.gdgoc.domain.recruit.member.exception.RecruitMemberErrorCode.RECRUIT_MEMBER_NOT_FOUND;

import inha.gdgoc.domain.recruit.member.dto.response.StaffMemberResponse;
import inha.gdgoc.domain.recruit.member.entity.StaffPayment;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.exception.RecruitMemberException;
import inha.gdgoc.domain.recruit.member.repository.StaffPaymentRepository;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import inha.gdgoc.domain.semester.service.CurrentStaffService;
import inha.gdgoc.global.audit.AuditDetail;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 부원 지원서 없이 이번 학기 명단에 드는 운영진과 그 회비. */
@Service
@RequiredArgsConstructor
public class StaffMemberService {

    private final CurrentStaffService currentStaffService;
    private final CurrentSemesterService currentSemesterService;
    private final StaffPaymentRepository paymentRepository;

    @Transactional(readOnly = true)
    public List<StaffMemberResponse> findAll() {
        AdmissionSemester semester = currentSemesterService.current();
        Set<Long> paid = paymentRepository.findPaidUserIds(semester);
        return currentStaffService.findAllWithoutMemberApplication().stream()
            .map(staff -> StaffMemberResponse.from(staff, semester, paid.contains(staff.user().getId())))
            .toList();
    }

    /**
     * 이번 학기 회비 납부를 바꾼다. 부원과 달리 역할은 바뀌지 않는다.
     *
     * <p>부원 지원서가 있는 운영진은 그 지원서로 관리하므로 여기서는 찾을 수 없다고 답한다.
     */
    @Transactional
    public void updatePayment(Long userId, boolean isPayed) {
        AdmissionSemester semester = currentSemesterService.lockCurrent();
        if (currentStaffService.findAllWithoutMemberApplication().stream()
            .noneMatch(staff -> staff.user().getId().equals(userId))) {
            throw new RecruitMemberException(RECRUIT_MEMBER_NOT_FOUND);
        }

        Optional<StaffPayment> existing = paymentRepository.findBySemesterAndUserId(semester, userId);
        if (existing.isPresent() == isPayed) {
            return;
        }
        AuditDetail.change("회비", paidLabel(!isPayed), paidLabel(isPayed));
        existing.ifPresentOrElse(
            paymentRepository::delete,
            () -> paymentRepository.save(StaffPayment.of(semester, userId)));
    }

    private static String paidLabel(boolean isPayed) {
        return isPayed ? "납부" : "미납";
    }
}
