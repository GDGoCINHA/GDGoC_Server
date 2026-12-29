package inha.gdgoc.domain.board.common.service;

import inha.gdgoc.domain.board.event.repository.EventBoardJpaRepository;
import inha.gdgoc.domain.board.free.repository.FreeBoardCommentJpaRepository;
import inha.gdgoc.domain.board.free.repository.FreeBoardJpaRepository;
import inha.gdgoc.domain.board.notice.repository.NoticeBoardJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 글과 댓글에 복사해 둔 작성자 이름을 바꾼다. 삭제된 글도 복원될 수 있으므로 함께 바꾼다. */
@Service
@RequiredArgsConstructor
public class BoardAuthorService {

  private final EventBoardJpaRepository eventBoardRepository;
  private final NoticeBoardJpaRepository noticeBoardRepository;
  private final FreeBoardJpaRepository freeBoardRepository;
  private final FreeBoardCommentJpaRepository freeBoardCommentRepository;

  @Transactional
  public void renameAuthor(Long authorId, String authorName) {
    eventBoardRepository.renameAuthor(authorId, authorName);
    noticeBoardRepository.renameAuthor(authorId, authorName);
    freeBoardRepository.renameAuthor(authorId, authorName);
    freeBoardCommentRepository.renameAuthor(authorId, authorName);
  }
}
