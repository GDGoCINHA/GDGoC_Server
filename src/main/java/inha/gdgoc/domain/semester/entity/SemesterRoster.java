package inha.gdgoc.domain.semester.entity;

import inha.gdgoc.domain.recruit.member.entity.RecruitMember;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학기가 끝날 때 남기는 명단 한 줄.
 *
 * <p>계정을 가리키는 대신 값을 복사한다. 이후 프로필을 고치거나 계정을 지워도 그 학기 기록은 변하지 않아야 한다.
 */
@Entity
@Table(
    name = "semester_roster",
    uniqueConstraints = @UniqueConstraint(
        name = "ux_semester_roster_semester_user",
        columnNames = {"semester_code", "user_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SemesterRoster extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "semester_code", nullable = false, length = 10)
    private AdmissionSemester semester;

    /** 회비를 냈지만 가입하지 않은 사람은 비어 있다. */
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "recruit_member_id")
    private Long recruitMemberId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "student_id", nullable = false)
    private String studentId;

    @Column(name = "major", nullable = false)
    private String major;

    @Column(name = "phone_number", nullable = false)
    private String phoneNumber;

    @Column(name = "email", nullable = false)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 32)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "team", length = 32)
    private TeamType team;

    @Column(name = "is_payed", nullable = false)
    private boolean payed;

    /** 전환 직후의 역할. 계정이 없으면 비어 있다. */
    @Enumerated(EnumType.STRING)
    @Column(name = "role_after", length = 32)
    private UserRole roleAfter;

    public static SemesterRoster of(
        AdmissionSemester semester, User user, UserRole role, TeamType team, UserRole roleAfter) {
        SemesterRoster row = new SemesterRoster();
        row.semester = semester;
        row.userId = user.getId();
        row.name = user.getName();
        row.studentId = user.getStudentId();
        row.major = user.getMajor();
        row.phoneNumber = user.getPhoneNumber();
        row.email = user.getEmail();
        row.role = role;
        row.team = team;
        row.roleAfter = roleAfter;
        return row;
    }

    /** 회비를 냈지만 MEMBER 로 올라간 계정이 없는 지원자. {@code account} 는 GUEST 계정이거나 null 이다. */
    public static SemesterRoster ofPaidApplicant(RecruitMember application, User account, UserRole roleAfter) {
        SemesterRoster row = new SemesterRoster();
        row.semester = application.getAdmissionSemester();
        row.userId = account == null ? null : account.getId();
        row.name = application.getName();
        row.studentId = application.getStudentId();
        row.major = application.getMajor();
        row.phoneNumber = application.getPhoneNumber();
        row.email = application.getEmail();
        row.role = UserRole.MEMBER;
        row.roleAfter = roleAfter;
        row.linkPaidApplication(application.getId());
        return row;
    }

    /** 부원 지원서 없이 회비를 낸 운영진. */
    public void markPaid() {
        this.payed = true;
    }

    public void linkPaidApplication(Long recruitMemberId) {
        this.recruitMemberId = recruitMemberId;
        this.payed = true;
    }
}
