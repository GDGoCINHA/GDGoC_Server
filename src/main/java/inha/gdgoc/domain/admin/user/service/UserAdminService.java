package inha.gdgoc.domain.admin.user.service;

import inha.gdgoc.domain.admin.user.dto.request.UpdateUserRoleTeamRequest;
import inha.gdgoc.domain.admin.user.dto.response.UserSummaryResponse;
import inha.gdgoc.domain.board.common.service.BoardAuthorService;
import inha.gdgoc.domain.club.member.service.ClubMemberService;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.audit.AuditDetail;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.exception.GlobalErrorCode;
import inha.gdgoc.global.security.AccessGuard;
import inha.gdgoc.global.security.AccessGuard.AccessCondition;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserAdminService {

    private static final AccessCondition[] WITHDRAW_CONDITIONS = {
        AccessCondition.atLeast(UserRole.LEAD), AccessCondition.of(UserRole.CORE, TeamType.HR)
    };

    private final UserRepository userRepository;
    private final ClubMemberService clubMemberService;
    private final BoardAuthorService boardAuthorService;
    private final AccessGuard accessGuard;

    /**
     * 관리자 유저 목록. {@code role}·{@code team} 은 null 이면 걸지 않는다.
     *
     * <p>{@code q} 는 이름·이메일·학번을 훑는다. 학과(major)는 뺐다 — DB 에는 코드값이
     * 들어 있고 화면은 한글 라벨을 보여 주므로, 보이는 대로 쳐도 걸리지 않는다.
     */
    @Transactional(readOnly = true)
    public Page<UserSummaryResponse> listUsers(String q, UserRole role, TeamType team, Pageable pageable) {
        Pageable fixed = rewriteSort(pageable);
        return userRepository.findSummaries(q, role, team, fixed);
    }

    private Pageable rewriteSort(Pageable pageable) {
        Sort original = pageable.getSort();
        if (original.isUnsorted()) {
            return pageable;
        }

        Sort composed = Sort.unsorted();
        boolean hasUserRoleOrder = false;
        boolean hasTeamOrder = false;
        final String roleRankCase =
                "(CASE " +
                        " WHEN u.userRole = 'GUEST'     THEN 0 " +
                        " WHEN u.userRole = 'MEMBER'    THEN 1 " +
                        " WHEN u.userRole = 'CORE'      THEN 2 " +
                        " WHEN u.userRole = 'LEAD'      THEN 3 " +
                        " WHEN u.userRole = 'ORGANIZER' THEN 4 " +
                        " WHEN u.userRole = 'ADMIN'     THEN 5 " +
                        " ELSE -1 END)";

        for (Sort.Order o : original) {
            String prop = o.getProperty();
            Sort.Direction dir = o.getDirection();

            if ("userRole".equals(prop)) {
                hasUserRoleOrder = true;
                composed = composed.and(JpaSort.unsafe(dir, roleRankCase));
            } else if ("team".equals(prop)) {
                hasTeamOrder = true;
                composed = composed.and(Sort.by(new Sort.Order(dir, "team")));
            } else {
                composed = composed.and(Sort.by(new Sort.Order(dir, prop)));
            }
        }

        if (hasUserRoleOrder) {
            composed = composed.and(Sort.by("name").ascending());
        }

        if (hasTeamOrder) {
            composed = composed.and(JpaSort.unsafe(Sort.Direction.DESC, roleRankCase));
            composed = composed.and(Sort.by("name").ascending());
        }

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), composed);
    }

    @Transactional
    public void updateRoleAndTeam(CustomUserDetails editor, Long targetUserId, UpdateUserRoleTeamRequest req) {
        Long editorUserId = editor.getUserId();
        UserRole editorRole;
        TeamType editorTeam;

        if (editorUserId == null) {
            editorRole = editor.getRole();
            editorTeam = editor.getTeam();
            if (editorRole != UserRole.ADMIN) {
                throw new BusinessException(GlobalErrorCode.UNAUTHORIZED_USER);
            }
        } else {
            User editorUser = getEditor(editor);
            editorRole = editorUser.getUserRole();
            editorTeam = editorUser.getTeam();
        }

        User target = getTarget(targetUserId);

        if (editorUserId != null && Objects.equals(editorUserId, target.getId())) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "자기 자신의 정보는 수정할 수 없습니다.");
        }
        UserRole targetCurrentRole = target.getUserRole();

        UserRole newRole = (req.role() != null ? req.role() : targetCurrentRole);
        TeamType requestedTeam = (req.team() != null ? req.team() : target.getTeam());

        TeamType newTeam = isTeamAssignableRole(newRole) ? requestedTeam : null;

        if (!(editorRole.rank() > targetCurrentRole.rank())) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "동급/상위 사용자의 정보는 변경할 수 없습니다.");
        }
        if (!(editorRole.rank() > newRole.rank())) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "자신보다 크거나 같은 권한으로 변경할 수 없습니다.");
        }

        switch (editorRole) {
            case ADMIN -> {
            }
            case ORGANIZER -> {
                if (targetCurrentRole == UserRole.ADMIN) {
                    throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "ADMIN 사용자는 수정할 수 없습니다.");
                }
            }
            case LEAD, CORE -> validateLeadAndCorePolicy(editorRole, editorTeam, target, req, targetCurrentRole, newRole);
            default -> throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER);
        }

        targetChange(target, newRole, newTeam);
    }

    @Transactional
    public void updateUserRoleWithRules(CustomUserDetails me, Long targetUserId, UserRole newRole) {
        var meRole = me.getRole();
        var meTeam = me.getTeam();

        User target = getTarget(targetUserId);

        if (Objects.equals(me.getUserId(), targetUserId)) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "자기 자신의 역할은 변경할 수 없습니다.");
        }

        UserRole current = target.getUserRole();

        boolean isHrCore = (meRole == UserRole.CORE) && (meTeam == TeamType.HR);
        if (isHrCore) {
            if (current == UserRole.GUEST && newRole == UserRole.MEMBER) {
                targetChange(target, UserRole.MEMBER, null);
                return;
            }
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "HR-CORE는 GUEST→MEMBER 변경만 가능");
        }

        boolean higherThanCurrent = meRole.rank() > current.rank();
        boolean higherThanNew = meRole.rank() > newRole.rank();
        if (!higherThanCurrent || !higherThanNew) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "요청한 역할 변경 권한이 없습니다.");
        }

        targetChange(target, newRole, target.getTeam());
    }

    /**
     * 탈퇴 처리. 본인은 할 수 없고 운영진만 한다.
     *
     * <p>HR팀 운영진과 LEAD 이상이 자기보다 낮은 역할만 처리한다. 토큰이 아니라 DB 에 있는 지금 역할로 판정한다.
     *
     * <p>글·댓글·출석 같은 기록이 계정을 참조하므로 행을 지우지 않고 개인정보만 지운다. 되돌릴 수 없다.
     */
    @Transactional
    public void withdrawUserWithRules(CustomUserDetails me, Long targetUserId) {
        UserRole editorRole = me.getRole();
        TeamType editorTeam = me.getTeam();
        // 관리자 로그인 계정은 users 에 행이 없어 userId 가 null 이다.
        if (me.getUserId() != null) {
            User editor = getEditor(me);
            editorRole = editor.getUserRole();
            editorTeam = editor.getTeam();
        }
        User target = getTarget(targetUserId);

        if (Objects.equals(me.getUserId(), target.getId())) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "자기 자신은 탈퇴 처리할 수 없습니다.");
        }

        if (!accessGuard.check(editorRole, editorTeam, WITHDRAW_CONDITIONS)) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "HR팀 운영진과 LEAD 이상만 탈퇴 처리할 수 있습니다.");
        }
        if (!(editorRole.rank() > target.getUserRole().rank())) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "동급/상급 사용자는 탈퇴 처리할 수 없습니다.");
        }

        clubMemberService.leaveAll(target.getId());
        boardAuthorService.renameAuthor(target.getId(), User.WITHDRAWN_NAME);
        target.withdraw(Instant.now());
        userRepository.save(target);
        log.warn("[user] 탈퇴 처리 - target={}, by={}", target.getId(), me.getUserId());
    }

    /** 탈퇴한 계정은 없는 사용자로 본다. */
    private User getTarget(Long userId) {
        return userRepository.findById(userId)
                .filter(user -> !user.isWithdrawn())
                .orElseThrow(() -> new BusinessException(GlobalErrorCode.RESOURCE_NOT_FOUND));
    }

    private User getEditor(CustomUserDetails editor) {
        return userRepository.findById(editor.getUserId())
                .orElseThrow(() -> new BusinessException(GlobalErrorCode.UNAUTHORIZED_USER));
    }

    private void validateLeadAndCorePolicy(
            UserRole editorRole,
            TeamType editorTeam,
            User target,
            UpdateUserRoleTeamRequest req,
            UserRole targetCurrentRole,
            UserRole newRole
    ) {
        if (editorTeam == null) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, editorRole + " 토큰에 팀 정보가 없습니다.");
        }

        if (editorRole == UserRole.LEAD) {
            if (!(targetCurrentRole == UserRole.GUEST || targetCurrentRole == UserRole.MEMBER || targetCurrentRole == UserRole.CORE)) {
                throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "LEAD는 GUEST/MEMBER/CORE만 수정할 수 있습니다.");
            }
            if (!(newRole == UserRole.GUEST || newRole == UserRole.MEMBER || newRole == UserRole.CORE)) {
                throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "LEAD는 GUEST/MEMBER/CORE로만 변경할 수 있습니다.");
            }
        }

        if (editorRole == UserRole.CORE) {
            if (!(targetCurrentRole == UserRole.GUEST || targetCurrentRole == UserRole.MEMBER)) {
                throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "CORE는 GUEST/MEMBER만 수정할 수 있습니다.");
            }
            if (!(newRole == UserRole.GUEST || newRole == UserRole.MEMBER)) {
                throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "CORE는 GUEST/MEMBER로만 변경할 수 있습니다.");
            }
        }

        if (editorTeam == TeamType.HR) {
            return;
        }

        if (!Objects.equals(target.getTeam(), editorTeam)) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, "다른 팀 사용자는 수정할 수 없습니다.");
        }
        if (req.team() != null && !Objects.equals(req.team(), editorTeam)) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER, editorRole + "는 팀을 변경할 수 없습니다.");
        }
    }

    private void targetChange(User target, UserRole newRole, TeamType newTeam) {
        if (!isTeamAssignableRole(newRole)) {
            newTeam = null;
        }
        AuditDetail.change("역할", target.getUserRole(), newRole);
        AuditDetail.change("팀", target.getTeam(), newTeam);
        target.changeRole(newRole);
        target.changeTeam(newTeam);
        userRepository.save(target);
    }

    private boolean isTeamAssignableRole(UserRole role) {
        return role == UserRole.CORE || role == UserRole.LEAD;
    }
}
