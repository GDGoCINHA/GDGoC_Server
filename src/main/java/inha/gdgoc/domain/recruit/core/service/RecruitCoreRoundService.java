package inha.gdgoc.domain.recruit.core.service;

import inha.gdgoc.domain.recruit.core.config.RecruitCoreSessionResolver;
import inha.gdgoc.domain.recruit.core.dto.RecruitCoreRoundInfo;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreRound;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreRoundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 운영진 모집 회차와 차수를 읽고 바꾼다. 이미 받은 지원서의 회차와 차수는 바뀌지 않는다. */
@Service
@RequiredArgsConstructor
public class RecruitCoreRoundService {

    private final RecruitCoreRoundRepository repository;
    private final RecruitCoreSessionResolver sessionResolver;

    @Transactional(readOnly = true)
    public RecruitCoreRoundInfo getCurrent() {
        return sessionResolver.current();
    }

    @Transactional
    public RecruitCoreRoundInfo change(String session, int round, Long updatedBy) {
        RecruitCoreRound row = repository
            .findById(RecruitCoreRound.SINGLE_ID)
            .orElseGet(() -> RecruitCoreRound.create(session, round, updatedBy));
        row.change(session, round, updatedBy);
        repository.save(row);
        return new RecruitCoreRoundInfo(session, round);
    }
}
