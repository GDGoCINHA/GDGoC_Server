package inha.gdgoc.domain.recruit.form.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RecruitAnswerFileTest {

    private static final String UUID_PREFIX = "123e4567-e89b-12d3-a456-426614174000-";

    @ParameterizedTest
    @CsvSource({
        "user/7/recruit/core/" + UUID_PREFIX + "발표 자료.pdf, 발표 자료.pdf",
        "user/7/recruit/core/" + UUID_PREFIX + "100%.pdf, 100%.pdf",
        "user/7/recruit/core/resume.pdf, resume.pdf",
        "https://bucket.example.com/a/" + UUID_PREFIX + "%EB%82%B4+%20a.pdf?v=1, 내+ a.pdf",
    })
    void 키에서_올린_파일의_이름만_꺼낸다(String stored, String name) {
        assertThat(RecruitAnswerFile.of(stored, null, false).name()).isEqualTo(name);
    }

    @Test
    void 자모로_풀린_한글_이름을_합친다() {
        assertThat(RecruitAnswerFile.of("a/\u1112\u1161\u11ab.pdf", null, false).name()).isEqualTo("한.pdf");
    }

    @Test
    void id_는_같은_키면_같고_키를_드러내지_않는다() {
        String id = RecruitAnswerFile.idOf("user/7/recruit/core/a.pdf");

        assertThat(id).matches("[0-9a-f]{32}")
            .isEqualTo(RecruitAnswerFile.idOf("user/7/recruit/core/a.pdf"))
            .isNotEqualTo(RecruitAnswerFile.idOf("user/7/recruit/core/b.pdf"));
    }

    @Test
    void 우리_버킷에_없는_파일만_바깥_주소를_준다() {
        String foreign = "https://cdn.example.com/legacy.pdf";

        assertThat(RecruitAnswerFile.of(foreign, foreign, true).externalUrl()).isEqualTo(foreign);
        assertThat(RecruitAnswerFile.of("user/7/a.pdf", "https://signed", false).externalUrl()).isNull();
    }
}
