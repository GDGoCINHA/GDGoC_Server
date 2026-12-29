package inha.gdgoc.domain.admin.recruit.core.service;

import inha.gdgoc.domain.recruit.core.entity.RecruitCoreInterviewer;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreVote;
import java.util.List;
import java.util.Optional;

/** 지원자 한 명의 면접관들. 정원과 합격에 필요한 동의 수를 여기서만 정한다. */
public record RecruitCoreInterviewPanel(List<RecruitCoreInterviewer> members) {

    public static final int MAX_INTERVIEWERS = 3;
    public static final int REQUIRED_APPROVALS = 2;

    public int approvals() {
        return (int) members.stream().filter(member -> member.getVote() == RecruitCoreVote.APPROVE).count();
    }

    public boolean isApproved() {
        return approvals() >= REQUIRED_APPROVALS;
    }

    public Optional<RecruitCoreInterviewer> find(Long userId) {
        return members.stream().filter(member -> member.isUser(userId)).findFirst();
    }

    /** 마지막 한 자리만 비었을 때, 면접관이 아닌 LEAD 이상이 투표하며 그 자리를 채울 수 있다. */
    public boolean needsSubstitute() {
        return members.size() == MAX_INTERVIEWERS - 1;
    }

    public boolean canVote(Long userId) {
        return find(userId).isPresent() || needsSubstitute();
    }
}
