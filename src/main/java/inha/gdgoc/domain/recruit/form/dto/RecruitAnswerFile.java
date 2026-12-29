package inha.gdgoc.domain.recruit.form.dto;

/**
 * 첨부 파일 하나. 지원서에는 S3 키만 저장하고, 응답을 만들 때마다 짧은 서명 주소로 바꾼다.
 */
public record RecruitAnswerFile(String name, String url) {

    /** 키의 파일 이름 앞에는 겹치지 않게 UUID 와 붙임표가 붙는다. */
    private static final int KEY_NAME_PREFIX_LENGTH = 37;

    static RecruitAnswerFile of(String key, String url) {
        String fileName = key.substring(key.lastIndexOf('/') + 1);
        return new RecruitAnswerFile(
            fileName.length() > KEY_NAME_PREFIX_LENGTH ? fileName.substring(KEY_NAME_PREFIX_LENGTH) : fileName, url);
    }
}
