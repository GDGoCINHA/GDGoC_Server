package inha.gdgoc.domain.club.term.service;

import inha.gdgoc.domain.club.club.entity.ClubTerm;
import inha.gdgoc.domain.club.club.repository.ClubTermRepository;
import inha.gdgoc.domain.club.common.exception.ClubErrorCode;
import inha.gdgoc.domain.club.term.dto.ClubTermCreateRequest;
import inha.gdgoc.domain.club.term.dto.ClubTermResponse;
import inha.gdgoc.domain.club.term.dto.ClubTermRollOverPreview;
import inha.gdgoc.domain.club.term.dto.ClubTermUpdateRequest;
import inha.gdgoc.global.exception.BusinessException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 기수 설정 (이름·참석 비율). 기수에는 날짜가 없으므로 「최신순」 = 나중에 만든 순이다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClubTermService {

  /** 기수가 하나도 없을 때 쓰는 참석 비율. DB 기본값과 같다. */
  private static final BigDecimal DEFAULT_ATTENDANCE_RATIO = new BigDecimal("0.50");

  private final ClubTermRepository clubTermRepository;

  public List<ClubTermResponse> findAll() {
    return clubTermRepository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
        .map(ClubTermResponse::from)
        .toList();
  }

  @Transactional
  public ClubTermResponse create(ClubTermCreateRequest req) {
    ClubTerm term =
        clubTermRepository.save(ClubTerm.create(req.name().strip(), req.attendanceRatio()));
    return ClubTermResponse.from(term);
  }

  @Transactional
  public ClubTermResponse update(Long termId, ClubTermUpdateRequest req) {
    ClubTerm term =
        clubTermRepository
            .findById(termId)
            .orElseThrow(() -> new BusinessException(ClubErrorCode.TERM_NOT_FOUND));
    term.requireOpen();
    term.update(req.name() == null ? null : req.name().strip(), req.attendanceRatio());
    return ClubTermResponse.from(term);
  }

  /** 학기를 전환하면 닫힐 기수. {@code nextName} 기수가 이미 있으면 그 기수는 닫지 않는다. */
  public ClubTermRollOverPreview previewRollOver(String nextName) {
    List<ClubTerm> closing = findClosing(nextName);
    if (closing.isEmpty()) {
      return new ClubTermRollOverPreview(List.of(), 0, 0);
    }
    List<Long> ids = closing.stream().map(ClubTerm::getId).toList();
    return new ClubTermRollOverPreview(
        closing.stream().map(ClubTerm::getName).toList(),
        clubTermRepository.countUnconfirmedClubs(ids),
        clubTermRepository.countPendingActivities(ids));
  }

  /** 열린 기수를 모두 닫고 새 기수를 연다. 참석 비율은 직전 기수를 따른다. 학기 전환이 부른다. */
  @Transactional
  public void rollOver(String nextName, Instant now) {
    BigDecimal ratio =
        clubTermRepository
            .findTopByClosedAtIsNullOrderByIdDesc()
            .or(clubTermRepository::findTopByOrderByIdDesc)
            .map(ClubTerm::getAttendanceRatio)
            .orElse(DEFAULT_ATTENDANCE_RATIO);
    findClosing(nextName).forEach(term -> term.close(now));
    boolean exists =
        clubTermRepository.findAllByClosedAtIsNullOrderById().stream()
            .anyMatch(term -> term.getName().equals(nextName));
    if (!exists) {
      clubTermRepository.save(ClubTerm.create(nextName, ratio));
    }
  }

  private List<ClubTerm> findClosing(String nextName) {
    return clubTermRepository.findAllByClosedAtIsNullOrderById().stream()
        .filter(term -> !term.getName().equals(nextName))
        .toList();
  }
}
