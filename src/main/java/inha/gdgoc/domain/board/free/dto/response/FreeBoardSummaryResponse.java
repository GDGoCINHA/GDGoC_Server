package inha.gdgoc.domain.board.free.dto.response;

import inha.gdgoc.domain.board.common.dto.WrittenSemesterResponse;
import java.time.Instant;

/** 목록 한 행. */
public record FreeBoardSummaryResponse(
    Long id, String title, String authorName, int viewCount, WrittenSemesterResponse semester,
    Instant createdAt) {}
