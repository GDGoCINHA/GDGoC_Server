package inha.gdgoc.domain.recruit.form.dto.response;

/**
 * 저장된 문서와 판 번호.
 *
 * @param revision 고칠 때마다 1씩 는다. 한 번도 저장하지 않아 기본 문서를 쓰면 0
 */
public record RecruitDocumentResponse<T>(int revision, T content) {}
