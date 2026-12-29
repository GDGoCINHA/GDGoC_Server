package inha.gdgoc.domain.board;

import static inha.gdgoc.domain.semester.SemesterFixtures.signIn;
import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import inha.gdgoc.domain.board.common.enums.SearchType;
import inha.gdgoc.domain.board.free.controller.FreeBoardCommentController;
import inha.gdgoc.domain.board.free.controller.FreeBoardController;
import inha.gdgoc.domain.board.free.dto.request.FreeBoardCommentCreateRequest;
import inha.gdgoc.domain.board.free.dto.request.FreeBoardCommentUpdateRequest;
import inha.gdgoc.domain.board.free.dto.request.FreeBoardCreateRequest;
import inha.gdgoc.domain.board.free.dto.request.FreeBoardUpdateRequest;
import inha.gdgoc.domain.board.notice.controller.NoticeBoardController;
import inha.gdgoc.domain.board.notice.dto.request.NoticeCreateRequest;
import inha.gdgoc.domain.board.notice.dto.request.NoticeUpdateRequest;
import inha.gdgoc.domain.board.notice.enums.NoticeCategory;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.semester.service.SemesterTransitionService;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.config.jwt.TokenProvider.CustomUserDetails;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.exception.GlobalErrorCode;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공지와 자유게시판은 학기가 지나도 남는다. 전환으로 GUEST 가 된 작성자도 자유게시판의 자기 글은 고칠 수 있고, 남의
 * 글과 새 글, 공지는 막혀야 한다.
 */
@ActiveProfiles("test")
@SpringBootTest
@Transactional
class BoardAcrossSemestersTest {

    @Autowired private FreeBoardController free;
    @Autowired private FreeBoardCommentController comments;
    @Autowired private NoticeBoardController notices;
    @Autowired private SemesterTransitionService transitionService;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EntityManager em;

    private Long organizerId;
    private Long authorId;
    private Long otherId;
    private Long postId;
    private Long commentId;
    private Long noticeId;
    private Long draftId;

    @BeforeEach
    void 지난_학기에_글을_쓰고_전환한다() {
        semesterRepository.save(Semester.start(AdmissionSemester.Y26_2, Instant.parse("2026-07-31T15:00:00Z")));
        organizerId = save("0001", UserRole.ORGANIZER);
        authorId = save("0002", UserRole.CORE);
        otherId = save("0003", UserRole.CORE);

        CustomUserDetails author = as(authorId, UserRole.CORE);
        postId = free.createPost(author, new FreeBoardCreateRequest("글", "본문", List.of())).getBody().data();
        commentId = comments.createComment(author, postId, new FreeBoardCommentCreateRequest("댓글", null))
            .getBody().data();
        noticeId = notice(author, true);
        draftId = notice(author, false);

        transitionService.transition(
            new SemesterTransitionRequest(AdmissionSemester.Y26_2, AdmissionSemester.Y27_1, List.of(), List.of()),
            organizerId);
        em.flush();
        em.clear();
        assertThat(userRepository.findById(authorId).orElseThrow().getUserRole()).isEqualTo(UserRole.GUEST);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void GUEST_가_된_작성자는_자유게시판_글을_고치고_지우고_되살린다() {
        CustomUserDetails author = as(authorId, UserRole.GUEST);

        free.updatePost(author, postId, new FreeBoardUpdateRequest("고친 글", null, null));
        assertThat(free.getPost(postId).getBody().data().title()).isEqualTo("고친 글");

        free.deletePost(author, postId);
        em.flush();
        assertThat(free.listDeletedPosts(author, 0, 15).getBody().data().getTotalElements()).isEqualTo(1);
        free.restorePost(author, postId);
        em.flush();
        assertThat(free.getPost(postId).getBody().data().id()).isEqualTo(postId);
    }

    @Test
    void GUEST_가_된_작성자는_댓글을_고치고_지운다() {
        CustomUserDetails author = as(authorId, UserRole.GUEST);

        comments.updateComment(author, commentId, new FreeBoardCommentUpdateRequest("고친 댓글"));
        assertThat(comments.listComments(postId).getBody().data().get(0).content()).isEqualTo("고친 댓글");
        comments.deleteComment(author, commentId);
        em.flush();
        assertThat(comments.listComments(postId).getBody().data()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"GUEST", "MEMBER"})
    void 운영진이_아니게_된_작성자는_자기_공지를_읽기만_한다(UserRole role) {
        CustomUserDetails author = as(authorId, role);

        assertThat(notices.getNotice(author, noticeId).getBody().data().title()).isEqualTo("공지");
        assertError(() -> notices.getNotice(author, draftId), GlobalErrorCode.RESOURCE_NOT_FOUND);
        assertThat(noticeCount(author)).isEqualTo(1);
        assertDenied(
            () -> notices.updateNotice(author, noticeId, new NoticeUpdateRequest("x", null, null, null, null)));
        assertDenied(() -> notices.deleteNotice(author, noticeId));
        assertDenied(() -> notices.restoreNotice(author, noticeId));
    }

    @Test
    void 새_학기에도_운영진인_작성자는_지난_공지를_고친다() {
        CustomUserDetails author = as(authorId, UserRole.CORE);

        notices.updateNotice(author, noticeId, new NoticeUpdateRequest("고친 공지", null, null, null, null));
        assertThat(notices.getNotice(author, noticeId).getBody().data().title()).isEqualTo("고친 공지");
        notices.deleteNotice(author, noticeId);
        em.flush();
        assertError(() -> notices.getNotice(author, noticeId), GlobalErrorCode.RESOURCE_NOT_FOUND);
    }

    @Test
    void 남의_글은_고치거나_지울_수_없다() {
        CustomUserDetails other = as(otherId, UserRole.GUEST);

        assertError(() -> free.updatePost(other, postId, new FreeBoardUpdateRequest("x", null, null)),
            GlobalErrorCode.FORBIDDEN_USER);
        assertError(() -> free.deletePost(other, postId), GlobalErrorCode.FORBIDDEN_USER);
        assertError(() -> comments.updateComment(other, commentId, new FreeBoardCommentUpdateRequest("x")),
            GlobalErrorCode.FORBIDDEN_USER);
        assertError(() -> comments.deleteComment(other, commentId), GlobalErrorCode.FORBIDDEN_USER);
        CustomUserDetails otherCore = as(otherId, UserRole.CORE);
        assertError(
            () -> notices.updateNotice(otherCore, noticeId, new NoticeUpdateRequest("x", null, null, null, null)),
            GlobalErrorCode.FORBIDDEN_USER);
        assertError(() -> notices.deleteNotice(otherCore, noticeId), GlobalErrorCode.FORBIDDEN_USER);

        free.deletePost(as(authorId, UserRole.GUEST), postId);
        em.flush();
        CustomUserDetails again = as(otherId, UserRole.GUEST);
        assertThat(free.listDeletedPosts(again, 0, 15).getBody().data().getTotalElements()).isZero();
        assertError(() -> free.restorePost(again, postId), GlobalErrorCode.FORBIDDEN_USER);
    }

    @Test
    void GUEST_는_새_글과_댓글과_공지를_쓸_수_없다() {
        CustomUserDetails author = as(authorId, UserRole.GUEST);

        assertThatThrownBy(() -> free.createPost(author, new FreeBoardCreateRequest("글", "본문", List.of())))
            .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(
            () -> comments.createComment(author, postId, new FreeBoardCommentCreateRequest("댓글", null)))
            .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> notice(author, true)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> notices.listDeletedNotices(author, 0, 15)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void 글마다_쓴_학기를_알려_준다() {
        // 전환 시각과 겹치지 않게 지난 글의 작성 시각을 옮긴다.
        writtenAt("free_board", postId, "2026-12-01T00:00:00Z");
        writtenAt("free_board_comment", commentId, "2026-12-01T00:00:00Z");
        writtenAt("notice_board", noticeId, "2026-06-30T00:00:00Z");
        CustomUserDetails organizer = as(organizerId, UserRole.ORGANIZER);
        Long newNoticeId = notice(organizer, true);
        em.flush();
        em.clear();

        assertThat(free.getPost(postId).getBody().data().semester())
            .extracting("label", "past").containsExactly("2026-2", true);
        assertThat(free.listPosts(0, 15, SearchType.TITLE, null).getBody().data().getContent().get(0).semester())
            .extracting("label", "past").containsExactly("2026-2", true);
        assertThat(comments.listComments(postId).getBody().data().get(0).semester())
            .extracting("label", "past").containsExactly("2026-2", true);
        // 등록된 첫 학기보다 앞선 글은 날짜로 정한다.
        assertThat(notices.getNotice(organizer, noticeId).getBody().data().semester())
            .extracting("label", "past").containsExactly("2026-1", true);
        // 1월에 전환해도 전환한 뒤에 쓴 글은 새 학기 글이다.
        assertThat(notices.getNotice(organizer, newNoticeId).getBody().data().semester())
            .extracting("label", "past").containsExactly("2027-1", false);
    }

    private void writtenAt(String table, Long id, String time) {
        em.createNativeQuery("update " + table + " set created_at = :time where id = :id")
            .setParameter("time", Instant.parse(time))
            .setParameter("id", id)
            .executeUpdate();
    }

    private Long notice(CustomUserDetails me, boolean published) {
        return notices.createNotice(
            me, new NoticeCreateRequest("공지", "본문", NoticeCategory.ETC, published, List.of())).getBody().data();
    }

    private long noticeCount(CustomUserDetails me) {
        return notices.listNotices(me, 0, 15, SearchType.TITLE, null).getBody().data().posts().getTotalElements();
    }

    private Long save(String key, UserRole role) {
        User saved = userRepository.save(user(key, role, null));
        return saved.getId();
    }

    private static CustomUserDetails as(Long userId, UserRole role) {
        signIn(userId, role, null);
        return (CustomUserDetails) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    /** 역할 부족. 서비스까지 가지 않고 막힌다. */
    private static void assertDenied(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(AccessDeniedException.class);
    }

    private static void assertError(ThrowingCallable call, GlobalErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(code);
    }
}
