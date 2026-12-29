package inha.gdgoc.domain.landing;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import inha.gdgoc.domain.landing.dto.LandingContentPayload.LandingHero;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

/** 첫 화면의 모집 문구는 나중에 추가한 칸이다. 이미 발행한 문서가 읽히지 않으면 첫 화면이 기본값으로 돌아간다. */
class LandingHeroRecruitBadgeTest {

    private static final String HERO = """
        {"photo":{"src":"/images/a.jpg","alt":"사진","caption":"","focusY":50},
         "titleLead":"앞","titleAccent":"GDGoC","titleTail":"","description":"","ctaNote":""%s}
        """;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void 문구가_없는_예전_문서도_읽히고_다시_저장할_수_있다() throws Exception {
        LandingHero hero = read("");

        assertThat(hero.recruitStatus()).isNull();
        assertThat(hero.recruitNote()).isNull();
        assertThat(validator.validate(hero)).isEmpty();
    }

    @Test
    void 저장한_문구를_그대로_돌려주고_빈_문구도_받는다() throws Exception {
        LandingHero hero = read(",\"recruitStatus\":\"2027-1 부원 모집 예정\",\"recruitNote\":\"\"");

        assertThat(hero.recruitStatus()).isEqualTo("2027-1 부원 모집 예정");
        assertThat(hero.recruitNote()).isEmpty();
        assertThat(validator.validate(hero)).isEmpty();
    }

    @Test
    void 너무_긴_문구는_거절한다() throws Exception {
        LandingHero hero = read(
            ",\"recruitStatus\":\"%s\",\"recruitNote\":\"%s\"".formatted("가".repeat(41), "가".repeat(61)));

        assertThat(validator.validate(hero)).hasSize(2);
    }

    private LandingHero read(String badge) throws Exception {
        return objectMapper.readValue(HERO.formatted(badge), LandingHero.class);
    }
}
