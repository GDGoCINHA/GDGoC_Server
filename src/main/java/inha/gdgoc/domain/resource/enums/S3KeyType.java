package inha.gdgoc.domain.resource.enums;

import lombok.Getter;

@Getter
public enum S3KeyType {

    recruitCore("recruit/core", false),
    recruitMember("recruit/member", false),
    /** 지원서 질문에 답으로 올리는 파일. 개인정보라 공개 주소로 내보내지 않는다. */
    recruitForm("recruit/form", false),
    profile("profile", true),
    boardEvent("board/event", true),
    boardNotice("board/notice", true),
    boardFree("board/free", true),
    landing("landing", true),
    club("club", true),
    clubActivity("club/activity", true),
    clubPost("club/post", true),
    clubGoal("club/goal", true);

    private final String value;

    /** 누구나 여는 주소로 내보내도 되는 용도인가. 개인정보가 담기면 false 로 두고 주소 없이 API 로만 주고받는다. */
    private final boolean publiclyReadable;

    S3KeyType(String value, boolean publiclyReadable) {
        this.value = value;
        this.publiclyReadable = publiclyReadable;
    }

    /** 이 용도로 해당 사용자가 올린 객체의 키가 시작하는 경로. */
    public String prefixOf(Long userId) {
        return "user/%d/%s/".formatted(userId, value);
    }
}
