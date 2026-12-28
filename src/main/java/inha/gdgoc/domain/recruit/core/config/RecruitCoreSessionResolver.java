package inha.gdgoc.domain.recruit.core.config;

import inha.gdgoc.domain.recruit.core.dto.RecruitCoreRoundInfo;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreRound;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreRoundRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 지금 모집 중인 운영진 회차(예: 2027-1)와 차수를 알려 준다.
 *
 * <p>운영진이 지정한 값을 쓴다. 다음 학기 운영진을 학기가 끝나기 전에 뽑기 때문에 날짜로 정하면 회차가
 * 어긋난다 — 27-1 지원서가 2026-2 로 저장된 적이 있다.
 *
 * <p>지정한 값이 없을 때만 날짜로 계산한다. 1~6월은 1학기, 7~12월은 2학기로 본다.
 */
@Component
public class RecruitCoreSessionResolver {

    private static final int FIRST_ROUND = 1;

    private final RecruitCoreRoundRepository roundRepository;
    private final Clock clock;

    @Autowired
    public RecruitCoreSessionResolver(RecruitCoreRoundRepository roundRepository) {
        this(roundRepository, Clock.system(ZoneId.of("Asia/Seoul")));
    }

    public RecruitCoreSessionResolver(RecruitCoreRoundRepository roundRepository, Clock clock) {
        this.roundRepository = roundRepository;
        this.clock = clock;
    }

    public RecruitCoreRoundInfo current() {
        return roundRepository
            .findById(RecruitCoreRound.SINGLE_ID)
            .map(row -> new RecruitCoreRoundInfo(row.getSession(), row.getRound()))
            .orElseGet(() -> new RecruitCoreRoundInfo(sessionByDate(), FIRST_ROUND));
    }

    private String sessionByDate() {
        LocalDate today = LocalDate.now(clock);
        int semester = (today.getMonthValue() <= 6) ? 1 : 2;
        return today.getYear() + "-" + semester;
    }
}
