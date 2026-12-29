package inha.gdgoc.domain.admin.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import inha.gdgoc.domain.auth.dto.GoogleUserInfo;
import inha.gdgoc.domain.auth.service.GoogleTokenVerifier;
import inha.gdgoc.domain.board.free.entity.FreeBoard;
import inha.gdgoc.domain.board.free.entity.FreeBoardComment;
import inha.gdgoc.domain.club.club.entity.Club;
import inha.gdgoc.domain.club.club.entity.ClubTerm;
import inha.gdgoc.domain.club.club.enums.ClubCategory;
import inha.gdgoc.domain.club.member.entity.ClubMember;
import inha.gdgoc.domain.club.member.enums.ClubMemberStatus;
import inha.gdgoc.domain.core.attendance.entity.AttendanceRecord;
import inha.gdgoc.domain.core.attendance.entity.Meeting;
import inha.gdgoc.domain.core.attendance.enums.AttendanceStatus;
import inha.gdgoc.domain.semester.service.CurrentSemesterService;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.config.jwt.TokenProvider;
import inha.gdgoc.support.AccessTokens;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 탈퇴 처리는 운영진만 한다. 활동 기록은 남기고 개인정보만 지운다. */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Import(AccessTokens.class)
@Transactional
class UserWithdrawalTest {

  private static final String WITHDRAWN_NAME = "탈퇴한 사용자";

  @Autowired private MockMvc mockMvc;
  @Autowired private AccessTokens accounts;
  @Autowired private UserRepository userRepository;
  @Autowired private CurrentSemesterService currentSemesterService;
  @Autowired private EntityManager em;
  @Autowired private TokenProvider tokenProvider;
  @MockitoBean private StringRedisTemplate redisTemplate;
  @MockitoBean private GoogleTokenVerifier googleTokenVerifier;

  private ValueOperations<String, String> sessions;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void setUp() {
    sessions = Mockito.mock(ValueOperations.class);
    given(redisTemplate.opsForValue()).willReturn(sessions);
  }

  @ParameterizedTest
  @CsvSource({
    "ORGANIZER,      , LEAD,      TECH",
    "ORGANIZER,      , GUEST,         ",
    "LEAD,       TECH, GUEST,         ",
    "LEAD,       TECH, MEMBER,        ",
    "LEAD,       TECH, CORE,      BD  ",
    "LEAD,       HR,   CORE,      TECH",
    "CORE,       HR,   GUEST,         ",
    "CORE,       HR,   MEMBER,        "
  })
  void HR팀_운영진과_LEAD_이상은_자기보다_낮은_역할을_탈퇴시킬_수_있다(
      UserRole role, TeamType team, UserRole targetRole, TeamType targetTeam) throws Exception {
    User target = save(targetRole, targetTeam);

    withdraw(target, accounts.bearer(save(role, team))).andExpect(status().isOk());

    assertThat(reload(target).isWithdrawn()).isTrue();
  }

  @ParameterizedTest
  @CsvSource({
    "GUEST,          , GUEST,         ",
    "MEMBER,         , GUEST,         ",
    "CORE,       TECH, GUEST,         ",
    "CORE,       TECH, MEMBER,        ",
    "CORE,       HR,   CORE,      TECH",
    "CORE,       HR,   LEAD,      TECH",
    "LEAD,       HR,   LEAD,      TECH",
    "LEAD,       TECH, ORGANIZER,     ",
    "ORGANIZER,      , ORGANIZER,     ",
    "ORGANIZER,      , ADMIN,         "
  })
  void 다른_팀_CORE_와_부원은_탈퇴시킬_수_없고_동급_이상도_탈퇴시킬_수_없다(
      UserRole role, TeamType team, UserRole targetRole, TeamType targetTeam) throws Exception {
    User target = save(targetRole, targetTeam);

    withdraw(target, accounts.bearer(save(role, team))).andExpect(status().isForbidden());

    assertThat(reload(target).isWithdrawn()).isFalse();
  }

  @ParameterizedTest
  @EnumSource(UserRole.class)
  void 본인은_탈퇴할_수_없다(UserRole role) throws Exception {
    User me = save(role, TeamType.HR);

    withdraw(me, accounts.bearer(me)).andExpect(status().isForbidden());

    assertThat(reload(me).isWithdrawn()).isFalse();
  }

  @Test
  void 로그인하지_않으면_탈퇴시킬_수_없다() throws Exception {
    mockMvc
        .perform(delete("/api/v1/admin/users/{id}", accounts.save(UserRole.MEMBER).getId()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void 관리자_로그인_계정도_탈퇴_처리할_수_있다() throws Exception {
    User target = accounts.save(UserRole.ORGANIZER);

    withdraw(target, "Bearer " + tokenProvider.createAdminAccessToken(1L, "root", "sid"))
        .andExpect(status().isOk());

    assertThat(reload(target).isWithdrawn()).isTrue();
  }

  @Test
  void 활동_기록이_있어도_탈퇴시킬_수_있고_기록은_이름만_바뀌어_남는다() throws Exception {
    User target = accounts.save(UserRole.CORE);
    FreeBoard post = persist(FreeBoard.create("제목", "본문", target.getId(), target.getName()));
    FreeBoardComment comment =
        persist(FreeBoardComment.create(post, null, "댓글", target.getId(), target.getName()));
    AttendanceRecord attendance = attendance(target);

    withdrawByOrganizer(target).andExpect(status().isOk());

    User withdrawn = reload(target);
    assertThat(withdrawn.getName()).isEqualTo(WITHDRAWN_NAME);
    assertThat(withdrawn.getUserRole()).isEqualTo(UserRole.GUEST);
    assertThat(withdrawn.getTeam()).isNull();
    assertThat(withdrawn.getImage()).isNull();
    assertThat(
            new String[] {
              withdrawn.getOauthSubject(),
              withdrawn.getEmail(),
              withdrawn.getStudentId(),
              withdrawn.getPhoneNumber()
            })
        .containsOnly("withdrawn-" + target.getId());
    assertThat(em.find(FreeBoard.class, post.getId()).getAuthorName()).isEqualTo(WITHDRAWN_NAME);
    assertThat(em.find(FreeBoardComment.class, comment.getId()).getAuthorName())
        .isEqualTo(WITHDRAWN_NAME);
    assertThat(em.find(AttendanceRecord.class, attendance.getId())).isNotNull();
  }

  @Test
  void 탈퇴한_계정의_토큰은_바로_쓸_수_없다() throws Exception {
    User target = accounts.save(UserRole.MEMBER);
    String token = accounts.bearer(target);
    given(sessions.get(anyString())).willReturn("sid::USER::" + target.getId());

    withdrawByOrganizer(target).andExpect(status().isOk());

    mockMvc
        .perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, token))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"rt\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  void 탈퇴한_계정은_목록에_없고_역할을_바꾸거나_다시_탈퇴시킬_수_없다() throws Exception {
    User target = accounts.save(UserRole.MEMBER);
    String organizer = accounts.bearer(UserRole.ORGANIZER);

    withdraw(target, organizer).andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/v1/admin/users")
                .param("q", WITHDRAWN_NAME)
                .header(HttpHeaders.AUTHORIZATION, organizer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.meta.totalElements").value(0));
    mockMvc
        .perform(
            patch("/api/v1/admin/users/{id}/role-team", target.getId())
                .header(HttpHeaders.AUTHORIZATION, organizer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"MEMBER\"}"))
        .andExpect(status().isNotFound());
    withdraw(target, organizer).andExpect(status().isNotFound());
  }

  @Test
  void 같은_구글_계정과_학번으로_다시_가입할_수_있다() throws Exception {
    User target = accounts.save(UserRole.MEMBER);
    String subject = target.getOauthSubject();
    given(googleTokenVerifier.verify("token"))
        .willReturn(
            GoogleUserInfo.builder().sub(subject).email("again@inha.edu").name("홍길동").build());

    withdrawByOrganizer(target).andExpect(status().isOk());

    mockMvc
        .perform(
            post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"idToken":"token","name":"홍길동","studentId":"12249999",
                     "phoneNumber":"01012345678","major":"CSE"}"""))
        .andExpect(status().isCreated());
    assertThat(userRepository.findByOauthSubject(subject).orElseThrow().getId())
        .isNotEqualTo(target.getId());
  }

  @Test
  void 소모임_리더는_리더를_넘기기_전에는_탈퇴시킬_수_없다() throws Exception {
    User leader = accounts.save(UserRole.MEMBER);
    persist(ClubMember.founder(club(leader), leader, Instant.now()));

    withdrawByOrganizer(leader).andExpect(status().isConflict());

    assertThat(reload(leader).getEmail()).isEqualTo(leader.getEmail());
  }

  @Test
  void 참여_중인_소모임에서는_나가고_신청은_취소된다() throws Exception {
    User leader = accounts.save(UserRole.MEMBER);
    User target = accounts.save(UserRole.MEMBER);
    ClubMember joined = persist(ClubMember.founder(club(leader), target, Instant.now()));
    ClubMember applied = persist(ClubMember.apply(club(leader), target, "신청", Instant.now()));

    withdrawByOrganizer(target).andExpect(status().isOk());

    assertThat(em.find(ClubMember.class, joined.getId()).getStatus())
        .isEqualTo(ClubMemberStatus.LEFT);
    assertThat(em.find(ClubMember.class, applied.getId()).getStatus())
        .isEqualTo(ClubMemberStatus.CANCELED);
  }

  private User save(UserRole role, TeamType team) {
    User user = accounts.save(role);
    user.changeTeam(team);
    return userRepository.save(user);
  }

  private ResultActions withdrawByOrganizer(User target) throws Exception {
    return withdraw(target, accounts.bearer(UserRole.ORGANIZER));
  }

  /** 제약 위반까지 드러나도록 요청 뒤에 DB 로 내보내고, 다음 조회는 DB 에서 읽게 한다. */
  private ResultActions withdraw(User target, String bearer) throws Exception {
    em.flush();
    em.clear();
    ResultActions result =
        mockMvc.perform(
            delete("/api/v1/admin/users/{id}", target.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer));
    em.flush();
    em.clear();
    return result;
  }

  private User reload(User user) {
    return userRepository.findById(user.getId()).orElseThrow();
  }

  private AttendanceRecord attendance(User user) {
    Meeting meeting =
        persist(
            Meeting.builder()
                .meetingDate(LocalDate.of(2099, 2, 1))
                .semester(currentSemesterService.current())
                .build());
    return persist(
        AttendanceRecord.builder()
            .meeting(meeting)
            .user(user)
            .status(AttendanceStatus.PRESENT)
            .build());
  }

  private Club club(User leader) {
    ClubTerm term = persist(ClubTerm.create("테스트", new BigDecimal("0.50")));
    return persist(
        Club.create(
            term,
            leader,
            "소모임",
            ClubCategory.STUDY,
            "소개",
            null,
            null,
            null,
            null,
            null,
            null,
            null));
  }

  private <T> T persist(T entity) {
    em.persist(entity);
    return entity;
  }
}
