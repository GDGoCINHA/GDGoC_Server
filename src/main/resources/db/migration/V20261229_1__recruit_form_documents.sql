-- 지원서 양식과 모집 안내 문구를 운영 페이지에서 고친다.
--
-- 종류마다 한 행이다. 행이 없으면 서버에 든 기본 문서(resources/recruit)를 쓰므로
-- 배포만으로는 지금 화면이 바뀌지 않는다.
CREATE TABLE recruit_document (
    kind       VARCHAR(16)  PRIMARY KEY,
    content    TEXT         NOT NULL,
    revision   INTEGER      NOT NULL,
    updated_by BIGINT       REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_recruit_document_revision CHECK (revision >= 1)
);

-- 제출 당시의 질문과 답변. 양식이 바뀌어도 지원서는 낸 그대로 보인다.
-- 이 컬럼이 생기기 전 지원서는 비어 있고, 그때는 예전 컬럼에서 읽는다.
ALTER TABLE core_recruit_applications ADD COLUMN form_answers JSONB;
ALTER TABLE recruit_member            ADD COLUMN form_answers JSONB;

-- 질문을 지울 수 있게 되면서 예전 고정 질문의 답이 없을 수 있다.
ALTER TABLE core_recruit_applications
    ALTER COLUMN motivation DROP NOT NULL,
    ALTER COLUMN wish       DROP NOT NULL,
    ALTER COLUMN strengths  DROP NOT NULL,
    ALTER COLUMN pledge     DROP NOT NULL;
