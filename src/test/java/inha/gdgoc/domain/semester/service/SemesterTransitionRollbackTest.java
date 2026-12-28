package inha.gdgoc.domain.semester.service;

import static inha.gdgoc.domain.semester.SemesterFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

import inha.gdgoc.domain.club.term.service.ClubTermService;
import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import inha.gdgoc.domain.semester.dto.request.SemesterTransitionRequest;
import inha.gdgoc.domain.semester.entity.Semester;
import inha.gdgoc.domain.semester.repository.SemesterRepository;
import inha.gdgoc.domain.semester.repository.SemesterRosterRepository;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** 전환이 중간에 실패하면 전부 되돌아가는지 본다. 실제 롤백을 보려고 테스트 트랜잭션을 걸지 않는다. */
@ActiveProfiles("test")
@SpringBootTest
class SemesterTransitionRollbackTest {

    private static final AdmissionSemester OLD = AdmissionSemester.Y26_2;

    @Autowired
    private SemesterTransitionService transitionService;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterRosterRepository rosterRepository;

    @Autowired
    private UserRepository userRepository;

    @MockitoSpyBean
    private ClubTermService clubTermService;

    private Long userId;

    @BeforeEach
    void setUp() {
        semesterRepository.save(Semester.start(OLD, Instant.parse("2026-08-01T00:00:00Z")));
        userId = userRepository.save(user("9001", UserRole.CORE, TeamType.TECH)).getId();
    }

    @AfterEach
    void cleanUp() {
        userRepository.deleteById(userId);
        semesterRepository.deleteAll();
    }

    @Test
    void 중간에_실패하면_역할도_명단도_학기도_바뀌지_않는다() {
        doThrow(new IllegalStateException("boom")).when(clubTermService).rollOver(anyString(), any());

        assertThatThrownBy(() -> transitionService.transition(
            new SemesterTransitionRequest(OLD, AdmissionSemester.Y27_1, List.of(), List.of()), userId))
            .hasMessage("boom");

        User user = userRepository.findById(userId).orElseThrow();
        assertThat(user.getUserRole()).isEqualTo(UserRole.CORE);
        assertThat(user.getTeam()).isEqualTo(TeamType.TECH);
        assertThat(rosterRepository.count()).isZero();
        assertThat(semesterRepository.findAll()).extracting(Semester::getCode).containsExactly(OLD);
    }
}
