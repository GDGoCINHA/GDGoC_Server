package inha.gdgoc.domain.semester.service;

import java.util.Locale;

/** 지원서·명단·계정이 같은 사람인지 볼 때 쓰는 키. 지원서에는 계정 id 가 없다. */
final class PersonKeys {

    private PersonKeys() {
    }

    static String email(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** 학번만 같으면 오타로 남에게 이어질 수 있어 이름까지 본다. */
    static String student(String studentId, String name) {
        return studentId.trim() + "/" + name.replaceAll("\\s+", "");
    }
}
