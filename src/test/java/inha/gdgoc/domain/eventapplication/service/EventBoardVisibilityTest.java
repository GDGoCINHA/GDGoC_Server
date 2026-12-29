package inha.gdgoc.domain.eventapplication.service;

import static inha.gdgoc.domain.eventapplication.exception.EventApplicationErrorCode.FORM_NOT_FOUND;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import inha.gdgoc.domain.board.event.entity.EventBoard;
import inha.gdgoc.domain.board.event.repository.EventBoardRepository;
import inha.gdgoc.domain.eventapplication.dto.request.AnonymousApplicationRequest;
import inha.gdgoc.domain.eventapplication.dto.request.EventApplicationSubmitRequest;
import inha.gdgoc.domain.eventapplication.entity.EventApplicationForm;
import inha.gdgoc.domain.eventapplication.repository.EventApplicationFormRepository;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.support.AccessTokens;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** 신청 폼은 게시글과 따로 저장된다. 글을 지우거나 숨긴 뒤에도 링크로 신청이 들어오던 것을 막는다. */
@ActiveProfiles("test")
@SpringBootTest
@Import(AccessTokens.class)
@Transactional
class EventBoardVisibilityTest {

  private static final EventApplicationSubmitRequest EMPTY =
      new EventApplicationSubmitRequest(List.of());

  @Autowired private EventApplicationService service;
  @Autowired private EventApplicationFormRepository formRepository;
  @Autowired private EventBoardRepository eventBoardRepository;
  @Autowired private AccessTokens accounts;

  private User user;
  private EventBoard board;

  @BeforeEach
  void setUp() {
    user = accounts.save(UserRole.MEMBER);
    LocalDate date = LocalDate.now().plusDays(1);
    board =
        eventBoardRepository.save(
            EventBoard.create(
                "행사", date, date, TeamType.TECH, null, "본문", true, user.getId(), user.getName()));
    EventApplicationForm form =
        EventApplicationForm.create(
            board.getId(), "행사", date, date, null, null, null, UserRole.MEMBER, true);
    form.changeAllowAnonymous(true);
    form.publish(Instant.parse("2026-08-01T00:00:00Z"));
    formRepository.saveAndFlush(form);
  }

  @Test
  void 공개된_행사는_신청할_수_있다() {
    assertThatCode(this::apply).doesNotThrowAnyException();
  }

  @Test
  void 삭제한_행사는_폼도_신청도_없는_것으로_다룬다() {
    board.softDelete();
    assertHidden();
  }

  @Test
  void 비공개로_돌린_행사는_폼도_신청도_없는_것으로_다룬다() {
    board.update(null, null, null, null, null, null, false);
    assertHidden();
  }

  @Test
  void 행사가_삭제돼도_이미_낸_신청은_취소할_수_있다() {
    apply();
    board.softDelete();

    assertThatCode(() -> service.cancel(board.getId(), user.getId())).doesNotThrowAnyException();
  }

  private void assertHidden() {
    assertNotFound(() -> service.getForm(board.getId(), user.getId(), UserRole.MEMBER));
    assertNotFound(() -> service.getForm(board.getId(), null, null));
    assertNotFound(this::apply);
    assertNotFound(
        () ->
            service.applyAnonymously(
                board.getId(),
                new AnonymousApplicationRequest(
                    "김철수", "12201234", "컴퓨터공학과", "010-1234-5678", true, List.of())));
  }

  private void apply() {
    service.apply(board.getId(), EMPTY, user.getId(), UserRole.MEMBER);
  }

  private static void assertNotFound(Runnable call) {
    assertThatThrownBy(call::run).hasFieldOrPropertyWithValue("errorCode", FORM_NOT_FOUND);
  }
}
