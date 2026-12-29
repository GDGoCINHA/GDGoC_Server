package inha.gdgoc.domain.admin.recruit.form.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * 모집 문서 저장. 문서 전체를 한 번에 보낸다.
 *
 * @param revision 고치기 시작할 때 받은 판 번호
 */
public record RecruitDocumentSaveRequest<T>(@NotNull Integer revision, @Valid @NotNull T content) {}
