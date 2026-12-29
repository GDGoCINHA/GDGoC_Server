package inha.gdgoc.domain.user.entity;

import inha.gdgoc.domain.study.entity.Study;
import inha.gdgoc.domain.study.entity.StudyAttendee;
import inha.gdgoc.domain.user.enums.DevRole;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.entity.BaseEntity;
import inha.gdgoc.global.util.EncryptUtil;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Builder.Default;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Builder
@Getter
@Entity
@Table(name = "users")
// 바뀐 컬럼만 저장한다. 전체를 저장하면 프로필 수정이 그 사이 학기 전환으로 바뀐 역할을 되돌린다.
@DynamicUpdate
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class User extends BaseEntity {

    public static final String WITHDRAWN_NAME = "탈퇴한 사용자";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "oauth_subject", nullable = false, unique = true)
    private String oauthSubject;

    @Column(name = "major", nullable = false)
    private String major;

    @Column(name = "student_id", nullable = false)
    private String studentId;

    @Column(name = "phone_number", nullable = false)
    private String phoneNumber;

    @Column(name = "email", nullable = false)
    private String email;

    /** 직책. ADMIN 은 넣지 않는다. 권한을 판정할 때는 {@link #getAuthority()} 를 쓴다. */
    @Enumerated(EnumType.STRING)
    @Column(name = "user_role", nullable = false)
    @Default
    private UserRole userRole = UserRole.GUEST;

    /** 직책과 별개인 유지보수 권한. DB 에서만 부여하고 회수한다. */
    @Enumerated(EnumType.STRING)
    @Column(name = "dev_role", nullable = false, length = 20)
    @Default
    private DevRole devRole = DevRole.GENERAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "team")
    private TeamType team;

    @Enumerated(EnumType.STRING)
    @Column(name = "membership_status", nullable = false)
    @Default
    private MembershipStatus membershipStatus = MembershipStatus.PENDING;

    @Column(name = "image")
    private String image;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "socials")
    private SocialUrls social;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "careers")
    private Careers careers;

    @Column(name = "withdrawn_at")
    private Instant withdrawnAt;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Study> studies = new ArrayList<>();

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StudyAttendee> studyAttendees = new ArrayList<>();

    @Builder
    public User(
            String name, String oauthSubject, String major, String studentId, String phoneNumber,
            String email, UserRole userRole,
            TeamType team,
            String image, SocialUrls social, Careers careers
    ) {
        this.oauthSubject = oauthSubject;
        this.name = name;
        this.major = major;
        this.studentId = studentId;
        this.phoneNumber = phoneNumber;
        this.email = email;
        this.userRole = userRole;
        this.devRole = DevRole.GENERAL;
        this.team = team;
        this.image = image;
        this.social = (social != null ? social : new SocialUrls());
        this.careers = (careers != null ? careers : new Careers());
    }

    public void addStudy(Study study) {
        this.studies.add(study);
        if (study != null && study.getUser() != this) {
            study.setUser(this);
        }
    }

    public void addStudyAttendee(StudyAttendee studyAttendee) {
        this.studyAttendees.add(studyAttendee);
        if (studyAttendee != null && studyAttendee.getUser() != this) {
            studyAttendee.setUser(this);
        }
    }

    public void approve() {
        this.membershipStatus = MembershipStatus.APPROVED;
        if (this.userRole == UserRole.GUEST) {
            this.userRole = UserRole.MEMBER;
        }
    }
    public void reject() {
        this.membershipStatus = MembershipStatus.REJECTED;
    }

    public void updateProfile(String name, String major, String phoneNumber) {
        this.name = name;
        this.major = major;
        this.phoneNumber = phoneNumber;
    }

    public void updateImage(String image) {
        this.image = image;
    }

    /**
     * 개인정보를 지우고 탈퇴로 표시한다. 글·출석이 이 행을 참조하므로 행은 남긴다.
     *
     * <p>구글 식별자·학번·전화번호를 비워 두는 대신 바꿔 적는 것은 같은 사람이 다시 가입할 수 있게 하려는 것이다.
     */
    public void withdraw(Instant now) {
        String placeholder = "withdrawn-" + id;
        this.name = WITHDRAWN_NAME;
        this.oauthSubject = placeholder;
        this.email = placeholder;
        this.studentId = placeholder;
        this.phoneNumber = placeholder;
        this.major = "";
        this.image = null;
        this.social = new SocialUrls();
        this.careers = new Careers();
        this.userRole = UserRole.GUEST;
        this.devRole = DevRole.GENERAL;
        this.team = null;
        this.withdrawnAt = now;
    }

    public boolean isWithdrawn() {
        return withdrawnAt != null;
    }

    public enum MembershipStatus { PENDING, APPROVED, REJECTED }
    
    public boolean isGuest() {
        return this.userRole == UserRole.GUEST;
    }

    public boolean isAdmin() {
        return devRole == DevRole.ADMIN;
    }

    /** 권한 등급. ADMIN 이면 직책과 무관하게 최고 권한이다. */
    public UserRole getAuthority() {
        return isAdmin() ? UserRole.ADMIN : userRole;
    }

    /** 직책을 바꾼다. ADMIN 여부는 바뀌지 않는다. */
    public void changeRole(UserRole role) {
        if (role == UserRole.ADMIN) {
            throw new IllegalArgumentException("ADMIN 은 직책이 아닙니다.");
        }
        this.userRole = role;
    }

    public void changeTeam(TeamType team) { this.team = team; }
}
