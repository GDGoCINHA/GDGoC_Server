package inha.gdgoc.domain.recruit.core.service;

import inha.gdgoc.domain.recruit.core.config.RecruitCoreSessionResolver;
import inha.gdgoc.domain.recruit.core.dto.RecruitCoreRoundInfo;
import inha.gdgoc.domain.recruit.core.dto.request.RecruitCoreApplicationCreateRequest;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreApplicantDetailResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreApplicationCreateResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreEligibilityResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCoreMyApplicationResponse;
import inha.gdgoc.domain.recruit.common.dto.RecruitWindow;
import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.recruit.common.service.RecruitPeriodOverrideReader;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCorePeriodResponse;
import inha.gdgoc.domain.recruit.core.dto.response.RecruitCorePrefillResponse;
import inha.gdgoc.domain.recruit.core.entity.RecruitCoreApplication;
import inha.gdgoc.domain.recruit.core.enums.RecruitCorePeriodStatus;
import inha.gdgoc.domain.recruit.core.enums.RecruitCoreResultStatus;
import inha.gdgoc.domain.recruit.core.exception.RecruitCoreAlreadyAppliedException;
import inha.gdgoc.domain.recruit.core.exception.RecruitCoreAlreadyStaffException;
import inha.gdgoc.domain.recruit.core.exception.RecruitCoreApplicationNotFoundException;
import inha.gdgoc.domain.recruit.core.exception.RecruitCoreClosedException;
import inha.gdgoc.domain.recruit.core.exception.RecruitCoreNotOpenException;
import inha.gdgoc.domain.recruit.core.repository.RecruitCoreApplicationRepository;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormAnswer;
import inha.gdgoc.domain.recruit.form.service.RecruitDocumentService;
import inha.gdgoc.domain.recruit.form.service.RecruitFileService;
import inha.gdgoc.domain.resource.enums.S3KeyType;
import inha.gdgoc.domain.resource.exception.ResourceErrorCode;
import inha.gdgoc.domain.resource.exception.ResourceException;
import inha.gdgoc.domain.user.entity.User;
import inha.gdgoc.domain.user.enums.TeamType;
import inha.gdgoc.domain.user.enums.UserRole;
import inha.gdgoc.domain.user.repository.UserRepository;
import inha.gdgoc.global.exception.BusinessException;
import inha.gdgoc.global.exception.GlobalErrorCode;
import inha.gdgoc.global.util.MajorNormalizer;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class RecruitCoreApplicationService {

    private static final String UNIQUE_ROUND_INDEX = "ux_core_recruit_applications_user_session_round";

    private final RecruitCoreApplicationRepository repository;
    private final UserRepository userRepository;
    private final RecruitCoreSessionResolver recruitCoreSessionResolver;
    private final MajorNormalizer majorNormalizer;
    private final RecruitFileService recruitFileService;
    private final RecruitDocumentService recruitDocumentService;
    private final Instant configuredOpenAt;
    private final Instant configuredCloseAt;
    private final Clock clock;
    private final RecruitPeriodOverrideReader overrideReader;

    // 시각을 주입받는다. `Instant.now()` 를 직접 부르면 마감일이 지나는 순간
    // 테스트가 통째로 무너지고, 마감 동작 자체를 검증할 방법도 없다.
    // SemesterCalculator·RecruitCoreSessionResolver 와 같은 방식이다.
    //
    // 기간도 코드가 아니라 설정에서 받는다. 코드에 박으면 마감일이 지나는 순간
    // 아무도 모르게 API 가 막힌다 — 실제로 2026-03-14 부터 5개월간 그랬다.
    // 다음 모집은 환경변수만 바꾸면 된다.
    //
    // Instant 가 아니라 String 으로 받는 이유: Instant.parse() 는 'Z' 형식만 받아
    // '+09:00' 을 거부한다. .env 에 KST 를 그대로 적을 수 있어야 오프셋 계산 실수가 안 난다.
    @Autowired
    public RecruitCoreApplicationService(
        RecruitCoreApplicationRepository repository,
        UserRepository userRepository,
        RecruitCoreSessionResolver recruitCoreSessionResolver,
        MajorNormalizer majorNormalizer,
        RecruitFileService recruitFileService,
        RecruitDocumentService recruitDocumentService,
        @Value("${app.recruit.core.open-at}") String openAt,
        @Value("${app.recruit.core.close-at}") String closeAt,
        RecruitPeriodOverrideReader overrideReader
    ) {
        this(repository, userRepository, recruitCoreSessionResolver, majorNormalizer, recruitFileService, recruitDocumentService,
            OffsetDateTime.parse(openAt).toInstant(),
            OffsetDateTime.parse(closeAt).toInstant(),
            Clock.system(ZoneId.of("Asia/Seoul")),
            overrideReader);
    }

    /** 설정값만 쓰는 생성자. 테스트가 DB 없이 마감 동작을 검증할 때 쓴다. */
    public RecruitCoreApplicationService(
        RecruitCoreApplicationRepository repository,
        UserRepository userRepository,
        RecruitCoreSessionResolver recruitCoreSessionResolver,
        MajorNormalizer majorNormalizer,
        RecruitFileService recruitFileService,
        RecruitDocumentService recruitDocumentService,
        Instant openAt,
        Instant closeAt,
        Clock clock
    ) {
        this(repository, userRepository, recruitCoreSessionResolver, majorNormalizer, recruitFileService, recruitDocumentService,
            openAt, closeAt, clock, RecruitPeriodOverrideReader.NONE);
    }

    public RecruitCoreApplicationService(
        RecruitCoreApplicationRepository repository,
        UserRepository userRepository,
        RecruitCoreSessionResolver recruitCoreSessionResolver,
        MajorNormalizer majorNormalizer,
        RecruitFileService recruitFileService,
        RecruitDocumentService recruitDocumentService,
        Instant openAt,
        Instant closeAt,
        Clock clock,
        RecruitPeriodOverrideReader overrideReader
    ) {
        if (!openAt.isBefore(closeAt)) {
            throw new IllegalArgumentException(
                "app.recruit.core.open-at 은 close-at 보다 앞서야 한다: openAt=" + openAt
                    + ", closeAt=" + closeAt);
        }
        this.repository = repository;
        this.userRepository = userRepository;
        this.recruitCoreSessionResolver = recruitCoreSessionResolver;
        this.majorNormalizer = majorNormalizer;
        this.recruitFileService = recruitFileService;
        this.recruitDocumentService = recruitDocumentService;
        this.configuredOpenAt = openAt;
        this.configuredCloseAt = closeAt;
        this.clock = clock;
        this.overrideReader = overrideReader;
    }

    /** 관리자가 저장한 기간이 있으면 그것, 없으면 설정값. */
    private RecruitWindow window() {
        return overrideReader
            .find(RecruitType.CORE)
            .orElseGet(() -> new RecruitWindow(configuredOpenAt, configuredCloseAt));
    }

    @Transactional(readOnly = true)
    public RecruitCoreEligibilityResponse checkEligibility(Long userId) {
        validateRecruitmentOpen();
        RecruitCoreRoundInfo current = recruitCoreSessionResolver.current();
        String session = current.session();
        return findBlockingApplication(userId, current)
            .map(app -> RecruitCoreEligibilityResponse.ineligible(session, "ALREADY_APPLIED", app.getId()))
            .or(() -> userRepository.findById(userId)
                .filter(RecruitCoreApplicationService::isStaff)
                .map(user -> RecruitCoreEligibilityResponse.ineligible(session, "ALREADY_STAFF", null)))
            .orElseGet(() -> RecruitCoreEligibilityResponse.eligible(session));
    }

    @Transactional(readOnly = true)
    public RecruitCorePrefillResponse prefill(Long userId) {
        validateRecruitmentOpen();
        RecruitCoreRoundInfo current = recruitCoreSessionResolver.current();
        findBlockingApplication(userId, current)
            .ifPresent(existing -> {
                throw new RecruitCoreAlreadyAppliedException(current.session(), existing.getId());
            });

        User user = getUser(userId);
        requireNotStaff(user);
        return RecruitCorePrefillResponse.from(user);
    }

    @Transactional
    public RecruitCoreApplicationCreateResponse submit(Long userId, RecruitCoreApplicationCreateRequest request) {
        log.info("[recruit-core] 지원 접수 - userId={}, studentId={}, name={}, team={}",
            userId, request.snapshot().studentId(), request.snapshot().name(), request.team());

        validateRecruitmentOpen();
        RecruitCoreRoundInfo current = recruitCoreSessionResolver.current();
        String session = current.session();
        findBlockingApplication(userId, current)
            .ifPresent(existing -> {
                log.warn("[recruit-core] 지원 거절(중복) - userId={}, session={}, round={}, existingApplicationId={}",
                    userId, session, current.round(), existing.getId());
                throw new RecruitCoreAlreadyAppliedException(session, existing.getId());
            });

        User user = getUser(userId);
        requireNotStaff(user);
        List<String> fileUrls = request.fileUrls() == null
            ? List.of()
            : List.copyOf(request.fileUrls());
        // 응답에서 이 키를 서명해 주므로, 남의 키를 받으면 남의 지원서를 열어 주게 된다.
        String ownPrefix = S3KeyType.recruitCore.prefixOf(userId);
        if (!fileUrls.stream().allMatch(key -> key.startsWith(ownPrefix))) {
            throw new ResourceException(ResourceErrorCode.INVALID_FILE_KEY);
        }
        List<RecruitFormAnswer> commonAnswers = recruitDocumentService.acceptAnswers(
            RecruitType.CORE, request.formRevision(), request.answersByQuestionId(), userId);
        List<RecruitFormAnswer> teamAnswers = acceptTeamAnswers(userId, request);
        String cleanPhone = request.snapshot().phone().replaceAll("[^0-9]", "");
        RecruitCoreApplication application = RecruitCoreApplication.builder()
            .user(user)
            .session(session)
            .round(current.round())
            .name(request.snapshot().name())
            .studentId(request.snapshot().studentId())
            .phone(cleanPhone)
            .major(majorNormalizer.normalize(request.snapshot().major()))
            .email(request.snapshot().email())
            .team(request.team())
            .formAnswers(Stream.concat(commonAnswers.stream(), teamAnswers.stream()).toList())
            // 아래 네 칸은 배포를 되돌려도 답변이 보이도록 함께 채운다. 화면은 formAnswers 를 읽는다.
            .motivation(textOf(commonAnswers, "motivation"))
            .wish(textOf(commonAnswers, "wish"))
            .strengths(textOf(commonAnswers, "strengths"))
            .pledge(textOf(commonAnswers, "pledge"))
            .fileUrls(fileUrls)
            .resultStatus(RecruitCoreResultStatus.SUBMITTED)
            .build();

        RecruitCoreApplication saved = saveNew(application);
        log.info("[recruit-core] 지원 완료 - applicationId={}, userId={}, session={}, round={}, studentId={}, name={}, team={}",
            saved.getId(), userId, session, saved.getRound(), saved.getStudentId(), saved.getName(), saved.getTeam());
        return RecruitCoreApplicationCreateResponse.from(saved);
    }

    private List<RecruitFormAnswer> acceptTeamAnswers(Long userId, RecruitCoreApplicationCreateRequest request) {
        TeamType team = TeamType.fromOrNull(request.team());
        return team == null
            ? List.of()
            : recruitDocumentService.acceptTeamAnswers(
                team, request.teamFormRevision(), request.teamAnswersByQuestionId(), userId);
    }

    @Transactional(readOnly = true)
    public RecruitCoreMyApplicationResponse getMyApplication(Long userId) {
        return getMyApplications(userId).stream()
            .findFirst()
            .orElseThrow(RecruitCoreApplicationNotFoundException::new);
    }

    /** 이번 회차에 낸 모든 차수의 지원서. 최신 차수가 먼저 오고, 없으면 빈 목록이다. */
    @Transactional(readOnly = true)
    public List<RecruitCoreMyApplicationResponse> getMyApplications(Long userId) {
        String session = recruitCoreSessionResolver.current().session();
        return repository.findAllByUserIdAndSessionOrderByRoundDescIdDesc(userId, session).stream()
            .map(RecruitCoreMyApplicationResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public RecruitCoreApplicantDetailResponse getApplicantDetailForViewer(
        Long applicationId,
        Long viewerId,
        UserRole viewerRole
    ) {
        RecruitCoreApplication application = getViewableApplication(applicationId, viewerId, viewerRole);
        // LEAD 이상이라도 본인 지원서의 심사 메모는 볼 수 없다.
        boolean includeReview = !application.isOwnedBy(viewerId);
        return RecruitCoreApplicantDetailResponse.from(
            application, recruitFileService::describe, includeReview);
    }

    /** 지원서에 붙은 파일의 S3 키. 지원서를 볼 수 있는 사람만 얻는다. */
    @Transactional(readOnly = true)
    public List<String> getStoredFilesForViewer(Long applicationId, Long viewerId, UserRole viewerRole) {
        return getViewableApplication(applicationId, viewerId, viewerRole).storedFiles();
    }

    /** 지원서는 본인과 LEAD 이상만 본다. */
    private RecruitCoreApplication getViewableApplication(Long applicationId, Long viewerId, UserRole viewerRole) {
        RecruitCoreApplication application = repository.findById(applicationId)
            .orElseThrow(RecruitCoreApplicationNotFoundException::new);
        if (!application.isOwnedBy(viewerId) && !UserRole.hasAtLeast(viewerRole, UserRole.LEAD)) {
            throw new BusinessException(GlobalErrorCode.FORBIDDEN_USER);
        }
        return application;
    }

    private static String textOf(List<RecruitFormAnswer> answers, String questionId) {
        return answers.stream()
            .filter(answer -> answer.questionId().equals(questionId) && answer.value() instanceof String)
            .map(answer -> (String) answer.value())
            .findFirst()
            .orElse(null);
    }

    private RecruitCoreApplication getApplication(Long id) {
        return repository.findById(id)
            .orElseThrow(() -> new BusinessException(GlobalErrorCode.RESOURCE_NOT_FOUND));
    }

    /** 지금 차수의 지원을 막는 지원서. 앞 차수 불합격 지원서는 막지 않으며, 보존을 위해 수정하지도 않는다. */
    private Optional<RecruitCoreApplication> findBlockingApplication(Long userId, RecruitCoreRoundInfo current) {
        return repository.findAllByUserIdAndSessionOrderByRoundDescIdDesc(userId, current.session()).stream()
            .filter(application -> application.blocksApplyingTo(current.round()))
            .findFirst();
    }

    /** 거의 동시에 두 번 제출하면 앞의 중복 검사를 둘 다 지난다. 그때는 유니크 인덱스가 막는다. */
    private RecruitCoreApplication saveNew(RecruitCoreApplication application) {
        try {
            return repository.saveAndFlush(application);
        } catch (DataIntegrityViolationException ex) {
            String cause = ex.getMostSpecificCause().getMessage();
            if (cause != null && cause.contains(UNIQUE_ROUND_INDEX)) {
                throw new RecruitCoreAlreadyAppliedException(application.getSession(), null);
            }
            throw ex;
        }
    }

    /** 모집 회차와 상관없이 지금 운영진이면 받지 않는다. 다음 학기에 이어서 할 사람은 학기를 전환할 때 지정한다. */
    private static void requireNotStaff(User user) {
        if (isStaff(user)) {
            log.warn("[recruit-core] 지원 거절(운영진) - userId={}, role={}", user.getId(), user.getUserRole());
            throw new RecruitCoreAlreadyStaffException();
        }
    }

    private static boolean isStaff(User user) {
        return UserRole.hasAtLeast(user.getUserRole(), UserRole.CORE);
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new BusinessException(GlobalErrorCode.RESOURCE_NOT_FOUND));
    }

    private void logRecruitmentClosed(String phase, Instant boundary) {
        log.warn("[recruit-core] 지원 거절(기간) - phase={}, boundary={}", phase, boundary);
    }

    private void validateRecruitmentOpen() {
        RecruitWindow window = window();
        RecruitCorePeriodStatus status = getPeriodStatus();
        if (status == RecruitCorePeriodStatus.BEFORE_OPEN) {
            logRecruitmentClosed("BEFORE_OPEN", window.openAt());
            throw new RecruitCoreNotOpenException(window.openAt());
        }
        if (status == RecruitCorePeriodStatus.CLOSED) {
            logRecruitmentClosed("CLOSED", window.closeAt());
            throw new RecruitCoreClosedException(window.closeAt());
        }
    }

    @Transactional(readOnly = true)
    public RecruitCorePeriodResponse getPeriod() {
        RecruitWindow window = window();
        RecruitCoreRoundInfo current = recruitCoreSessionResolver.current();
        return new RecruitCorePeriodResponse(
            current.session(),
            current.round(),
            window.openAt(),
            window.closeAt(),
            getPeriodStatus(),
            overrideReader.findNotice(RecruitType.CORE));
    }

    public RecruitCorePeriodStatus getPeriodStatus() {
        RecruitWindow window = window();
        Instant now = Instant.now(clock);
        if (now.isBefore(window.openAt())) {
            return RecruitCorePeriodStatus.BEFORE_OPEN;
        }
        if (now.isAfter(window.closeAt())) {
            return RecruitCorePeriodStatus.CLOSED;
        }
        return RecruitCorePeriodStatus.OPEN;
    }

}
