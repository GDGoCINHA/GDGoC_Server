package inha.gdgoc.domain.recruit.core.entity;

import com.vladmihalcea.hibernate.type.json.JsonType;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormAnswer;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "core_recruit_applications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class RecruitCoreApplication extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "session", nullable = false, length = 32)
    private String session;

    /** 같은 회차 안의 차수. 1차 모집이면 1. */
    @Builder.Default
    @Column(name = "round", nullable = false)
    private int round = 1;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "student_id", nullable = false)
    private String studentId;

    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "major", nullable = false)
    private String major;

    @Column(name = "email", nullable = false)
    private String email;

    @Column(name = "team", nullable = false)
    private String team;

    /** 제출 당시의 질문과 답변. 양식을 고칠 수 있기 전에 낸 지원서에는 없고, 그때는 아래 네 칸을 읽는다. */
    @Type(JsonType.class)
    @Column(name = "form_answers", columnDefinition = "jsonb")
    private List<RecruitFormAnswer> formAnswers;

    @Column(name = "motivation", columnDefinition = "text")
    private String motivation;

    @Column(name = "wish", columnDefinition = "text")
    private String wish;

    @Column(name = "strengths", columnDefinition = "text")
    private String strengths;

    @Column(name = "pledge", columnDefinition = "text")
    private String pledge;

    @Type(JsonType.class)
    @Column(name = "file_urls", nullable = false, columnDefinition = "jsonb")
    private List<String> fileUrls;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "result_status", nullable = false, length = 32)
    private RecruitCoreResultStatus resultStatus = RecruitCoreResultStatus.SUBMITTED;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "result_note", columnDefinition = "text")
    private String resultNote;

    /** 합격 처리 직전의 역할과 팀. 합격하면 바로 CORE 가 되어 원래 값을 알 수 없으므로 남겨 둔다. */
    @Enumerated(EnumType.STRING)
    @Column(name = "role_before", length = 32)
    private UserRole roleBefore;

    @Enumerated(EnumType.STRING)
    @Column(name = "team_before", length = 32)
    private TeamType teamBefore;

    /** 서류를 통과한 시각. 비어 있는 채 불합격이면 서류 불합격이다. */
    @Column(name = "document_passed_at")
    private Instant documentPassedAt;

    @Column(name = "document_passed_by")
    private Long documentPassedBy;

    @Column(name = "document_note", columnDefinition = "text")
    private String documentNote;

    @Column(name = "interview_at")
    private Instant interviewAt;

    @Column(name = "interview_location", length = 200)
    private String interviewLocation;

    /** 지원자에게 보이는 면접 안내. */
    @Column(name = "interview_notice", length = 500)
    private String interviewNotice;

    public Long getId() {
        return id;
    }

    /** 이 지원서에 붙은 모든 파일의 S3 키. 첨부 칸과 파일 질문의 답을 합친다. */
    public List<String> storedFiles() {
        return Stream.concat(
                fileUrls == null ? Stream.empty() : fileUrls.stream(),
                formAnswers == null ? Stream.empty() : formAnswers.stream().flatMap(answer -> answer.storedFiles().stream()))
            .toList();
    }

    public boolean isOwnedBy(Long userId) {
        return userId != null && user != null && userId.equals(user.getId());
    }

    /**
     * 이 지원서 때문에 {@code currentRound} 차에 지원할 수 없는가.
     *
     * <p>앞 차수에서 불합격한 사람만 다음 차수에 다시 지원할 수 있다.
     */
    public boolean blocksApplyingTo(int currentRound) {
        return resultStatus != RecruitCoreResultStatus.REJECTED || round >= currentRound;
    }

    /** 서류를 통과시키고 면접으로 넘긴다. */
    public void passDocument(Long reviewerId, String note, Instant passedAt) {
        this.resultStatus = RecruitCoreResultStatus.INTERVIEW;
        this.documentPassedAt = passedAt;
        this.documentPassedBy = reviewerId;
        this.documentNote = note;
    }

    public void scheduleInterview(Instant interviewAt, String location, String notice) {
        this.interviewAt = interviewAt;
        this.interviewLocation = location;
        this.interviewNotice = notice;
    }

    public void accept(Long reviewerId, String note, Instant reviewedAt) {
        this.resultStatus = RecruitCoreResultStatus.ACCEPTED;
        this.reviewedAt = reviewedAt;
        this.reviewedBy = reviewerId;
        this.resultNote = note;
    }

    /** 합격으로 바뀌기 전의 역할과 팀을 남긴다. 사용자 정보를 바꾸기 전에 불러야 한다. */
    public void recordApplicantBefore(UserRole role, TeamType team) {
        this.roleBefore = role;
        this.teamBefore = team;
    }

    public void reject(Long reviewerId, String note, Instant reviewedAt) {
        this.resultStatus = RecruitCoreResultStatus.REJECTED;
        this.reviewedAt = reviewedAt;
        this.reviewedBy = reviewerId;
        this.resultNote = note;
    }
}
