package inha.gdgoc.domain.recruit.form.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import inha.gdgoc.domain.recruit.common.enums.RecruitType;
import inha.gdgoc.domain.recruit.common.service.RecruitPeriodOverrideReader;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormAnswer;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormPayload;
import inha.gdgoc.domain.recruit.form.dto.RecruitFormQuestion;
import inha.gdgoc.domain.recruit.form.dto.RecruitGuidePayload;
import inha.gdgoc.domain.recruit.form.dto.response.RecruitDocumentResponse;
import inha.gdgoc.domain.recruit.form.entity.RecruitDocument;
import inha.gdgoc.domain.recruit.form.enums.RecruitDocumentKind;
import inha.gdgoc.domain.recruit.form.exception.RecruitFormErrorCode;
import inha.gdgoc.domain.recruit.form.repository.RecruitDocumentRepository;
import inha.gdgoc.domain.resource.enums.S3KeyType;
import inha.gdgoc.global.exception.BusinessException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 지원서 양식과 모집 안내를 읽고 쓴다.
 *
 * <p>초안과 발행을 나누지 않는다. 저장하면 바로 지원 화면과 제출 검증이 새 양식을 쓴다.
 */
@Slf4j
@Service
public class RecruitDocumentService {

    private final RecruitDocumentRepository repository;
    private final ObjectMapper objectMapper;
    private final RecruitPeriodOverrideReader periodReader;
    private final Map<RecruitType, RecruitFormPayload> defaultForms;
    private final RecruitGuidePayload defaultGuide;

    /** 기본 문서는 뜰 때 읽는다. 파일이 깨졌으면 지원 접수가 아니라 부팅에서 드러나야 한다. */
    public RecruitDocumentService(
        RecruitDocumentRepository repository, ObjectMapper objectMapper, RecruitPeriodOverrideReader periodReader) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.periodReader = periodReader;
        this.defaultForms = Map.of(
            RecruitType.CORE, readDefault("core-form.json", RecruitFormPayload.class),
            RecruitType.MEMBER, readDefault("member-form.json", RecruitFormPayload.class));
        this.defaultGuide = readDefault("guide.json", RecruitGuidePayload.class);
    }

    @Transactional(readOnly = true)
    public RecruitDocumentResponse<RecruitFormPayload> getForm(RecruitType recruitType) {
        return read(
            RecruitDocumentKind.formOf(recruitType), RecruitFormPayload.class, defaultForms.get(recruitType));
    }

    @Transactional(readOnly = true)
    public RecruitDocumentResponse<RecruitGuidePayload> getGuide() {
        return read(RecruitDocumentKind.GUIDE, RecruitGuidePayload.class, defaultGuide);
    }

    /** @param revision 고치기 시작할 때 본 판 번호. 그 사이 다른 사람이 저장했으면 거절한다 */
    @Transactional
    public RecruitDocumentResponse<RecruitFormPayload> saveForm(
        RecruitType recruitType, int revision, RecruitFormPayload form, Long updatedBy) {
        RecruitFormValidator.validate(recruitType, form);
        return write(RecruitDocumentKind.formOf(recruitType), revision, form, updatedBy);
    }

    @Transactional
    public RecruitDocumentResponse<RecruitGuidePayload> saveGuide(
        int revision, RecruitGuidePayload guide, Long updatedBy) {
        return write(RecruitDocumentKind.GUIDE, revision, guide, updatedBy);
    }

    /**
     * 제출한 답변을 지금 양식으로 검사하고, 질문과 함께 보존할 모양으로 돌려준다.
     *
     * @param revision 지원자가 본 양식의 판 번호. 이 값을 보내지 않는 예전 화면이면 null
     * @param submitted 질문 id → 답변
     * @param applicantId 지원자. 본인이 올린 파일만 첨부할 수 있다
     */
    @Transactional(readOnly = true)
    public List<RecruitFormAnswer> acceptAnswers(
        RecruitType recruitType, Integer revision, Map<String, Object> submitted, Long applicantId) {
        RecruitDocumentResponse<RecruitFormPayload> form = getForm(recruitType);
        List<RecruitFormQuestion> questions = form.content().questions();
        boolean seenOtherForm = revision != null && revision != form.revision();
        boolean answeredRemovedQuestion = submitted.keySet().stream()
            .anyMatch(id -> questions.stream().noneMatch(question -> question.id().equals(id)));
        if (seenOtherForm || answeredRemovedQuestion) {
            throw new BusinessException(RecruitFormErrorCode.FORM_CHANGED);
        }

        String fileKeyPrefix = S3KeyType.recruitForm.prefixOf(applicantId);
        // 예전 화면은 면접 일시를 고르는 칸을 그리지 못한다. 그 화면에서 낸 지원서까지 막지 않는다.
        RecruitAnswerContext context = revision == null
            ? RecruitAnswerContext.withoutInterview(fileKeyPrefix)
            : RecruitAnswerContext.of(fileKeyPrefix, periodReader.findNotice(recruitType));

        // 답하지 않은 질문도 남긴다. 심사할 때 질문이 없었던 것과 답하지 않은 것이 구분된다.
        List<RecruitFormAnswer> answers = new ArrayList<>();
        for (RecruitFormQuestion question : questions) {
            Object value = RecruitAnswerValidator.validate(question, submitted.get(question.id()), context);
            answers.add(new RecruitFormAnswer(question.id(), question.type(), question.label(), value));
        }
        return List.copyOf(answers);
    }

    private <T> RecruitDocumentResponse<T> read(RecruitDocumentKind kind, Class<T> type, T defaultContent) {
        return repository.findById(kind)
            .map(document -> new RecruitDocumentResponse<>(document.getRevision(), deserialize(document, type)))
            .orElseGet(() -> new RecruitDocumentResponse<>(0, defaultContent));
    }

    private <T> RecruitDocumentResponse<T> write(
        RecruitDocumentKind kind, int revision, T content, Long updatedBy) {
        String json = serialize(content);
        RecruitDocument document = repository.findForUpdate(kind).orElse(null);
        if (revision != (document == null ? 0 : document.getRevision())) {
            throw new BusinessException(RecruitFormErrorCode.DOCUMENT_CONFLICT);
        }
        if (document == null) {
            document = RecruitDocument.create(kind, json, updatedBy);
        } else {
            document.change(json, updatedBy);
        }
        try {
            document = repository.saveAndFlush(document);
        } catch (DataIntegrityViolationException ex) {
            // 첫 저장은 잠글 행이 없어 둘이 동시에 들어올 수 있다. 그때는 기본키가 막는다.
            throw new BusinessException(RecruitFormErrorCode.DOCUMENT_CONFLICT);
        }
        log.info("[recruit-document] 수정 - kind={}, revision={}, by={}", kind, document.getRevision(), updatedBy);
        return new RecruitDocumentResponse<>(document.getRevision(), content);
    }

    private String serialize(Object content) {
        try {
            return objectMapper.writeValueAsString(content);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("모집 문서를 JSON 으로 바꾸지 못했다", ex);
        }
    }

    /** 깨진 문서를 기본 양식으로 바꿔치기하지 않는다. 지원자가 엉뚱한 질문에 답하게 된다. */
    private <T> T deserialize(RecruitDocument document, Class<T> type) {
        try {
            return objectMapper.readValue(document.getContent(), type);
        } catch (JsonProcessingException ex) {
            log.error("[recruit-document] 저장된 문서를 읽지 못했다 - kind={}", document.getKind(), ex);
            throw new BusinessException(RecruitFormErrorCode.DOCUMENT_UNREADABLE);
        }
    }

    private <T> T readDefault(String fileName, Class<T> type) {
        try (InputStream input = new ClassPathResource("recruit/" + fileName).getInputStream()) {
            return objectMapper.readValue(input, type);
        } catch (IOException ex) {
            throw new UncheckedIOException("기본 모집 문서를 읽지 못했다: " + fileName, ex);
        }
    }
}
