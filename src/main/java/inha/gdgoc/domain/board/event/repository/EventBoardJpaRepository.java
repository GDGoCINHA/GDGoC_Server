package inha.gdgoc.domain.board.event.repository;

import inha.gdgoc.domain.board.event.entity.EventBoard;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventBoardJpaRepository extends JpaRepository<EventBoard, Long> {

  Optional<EventBoard> findByIdAndDeletedAtIsNull(Long id);

  Optional<EventBoard> findByIdAndDeletedAtIsNotNull(Long id);

  @Modifying
  @Query("UPDATE EventBoard b SET b.authorName = :authorName WHERE b.authorId = :authorId")
  void renameAuthor(@Param("authorId") Long authorId, @Param("authorName") String authorName);
}
