package inha.gdgoc.domain.semester;

import inha.gdgoc.domain.admin.recruit.core.service.RecruitCoreInterviewPanel;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreInterviewer;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreVote;
import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.recruit.member.enums.EnrolledClassification;
import inha.gdgoc.domain.recruit.member.enums.Gender;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.DevRole;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** 학기 전환 테스트가 함께 쓰는 데이터. */
public final class SemesterFixtures {

    private SemesterFixtures() {
    }

    /** 학번·전화번호·이메일은 {@code key} 로 정한다. 같은 key 의 {@link #application} 과 이어진다. */
    public static User user(String key, UserRole role, TeamType team) {
        return user(key, role, team, false);
    }

    /** 직책이 {@code position} 인 ADMIN. */
    public static User admin(String key, UserRole position, TeamType team) {
        return user(key, position, team, true);
    }

    private static User user(String key, UserRole role, TeamType team, boolean admin) {
        return User.builder()
            .name("사용자" + key)
            .oauthSubject("semester-" + key)
            .major("CSE")
            .studentId("1220" + key)
            .phoneNumber("0100000" + key)
            .email("user" + key + "@inha.edu")
            .userRole(role)
            .devRole(admin ? DevRole.ADMIN : DevRole.GENERAL)
            .team(team)
            .build();
    }

    public static RecruitMember application(String key, AdmissionSemester semester, boolean payed) {
        return RecruitMember.builder()
            .name("사용자" + key)
            .studentId("1220" + key)
            .enrolledClassification(EnrolledClassification.FULL_REGISTRATION)
            .phoneNumber("0100000" + key)
            .email("user" + key + "@inha.edu")
            .gender(Gender.PRIVATE)
            .birth(LocalDate.of(2003, 3, 1))
            .major("CSE")
            .isPayed(payed)
            .admissionSemester(semester)
            .build();
    }

    public static RecruitCoreApplication coreApplication(
        User user, String session, RecruitCoreResultStatus status) {
        return RecruitCoreApplication.builder()
            .user(user)
            .session(session)
            .name(user.getName())
            .studentId(user.getStudentId())
            .phone(user.getPhoneNumber())
            .major(user.getMajor())
            .email(user.getEmail())
            .team("TECH")
            .motivation("m")
            .wish("w")
            .strengths("s")
            .pledge("p")
            .fileUrls(List.of())
            .resultStatus(status)
            .build();
    }

    /** 합격 처리에 필요한 만큼 동의한 면접관. 계정과 잇지 않아 누구의 지원서에나 쓸 수 있다. */
    public static List<RecruitCoreInterviewer> approvals(Long applicationId) {
        return IntStream.range(0, RecruitCoreInterviewPanel.REQUIRED_APPROVALS)
            .mapToObj(index -> {
                RecruitCoreInterviewer interviewer =
                    RecruitCoreInterviewer.of(applicationId, null, "면접관" + index, false);
                interviewer.vote(RecruitCoreVote.APPROVE, "동의", Instant.now());
                return interviewer;
            })
            .toList();
    }

    public static void signIn(Long userId, UserRole role, TeamType team) {
        CustomUserDetails details = new CustomUserDetails(userId, "tester", "session", List.of(), role, team);
        SecurityContextHolder.getContext()
            .setAuthentication(new UsernamePasswordAuthenticationToken(details, null, List.of()));
    }
}
