-- S3 전체 주소로 저장된 공개 파일을 CDN 주소로 바꾼다 (#404).
-- 새로 올린 파일은 이미 CDN 주소로 저장된다. 이 변환이 끝나야 버킷의 공개 읽기를 막을 수 있다.
--
-- 개인정보인 지원서·증빙(user/{id}/recruit/)은 CDN 이 제공하지 않으므로 공개 경로만 바꾼다.
-- 운영 DB 에는 운영 버킷, 개발 DB 에는 개발 버킷 주소만 있어 한 파일로 두 환경을 처리한다.

CREATE FUNCTION pg_temp.to_cdn_url(value TEXT) RETURNS TEXT AS $$
    SELECT regexp_replace(
        regexp_replace(
            value,
            'https://gdgoc-resources\.s3\.ap-northeast-2\.amazonaws\.com/(user/[0-9]+/(profile|board|landing|club)/)',
            'https://cdn.gdgocinha.com/\1', 'g'),
        'https://gdgoc-test-resources\.s3\.ap-northeast-2\.amazonaws\.com/(user/[0-9]+/(profile|board|landing|club)/)',
        'https://dev-cdn.gdgocinha.com/\1', 'g')
$$ LANGUAGE sql IMMUTABLE;

UPDATE users SET image = pg_temp.to_cdn_url(image)
WHERE image <> pg_temp.to_cdn_url(image);

UPDATE landing_content SET content = pg_temp.to_cdn_url(content)
WHERE content <> pg_temp.to_cdn_url(content);

UPDATE event_board SET content = pg_temp.to_cdn_url(content)
WHERE content <> pg_temp.to_cdn_url(content);

UPDATE notice_board SET content = pg_temp.to_cdn_url(content)
WHERE content <> pg_temp.to_cdn_url(content);

UPDATE free_board SET content = pg_temp.to_cdn_url(content)
WHERE content <> pg_temp.to_cdn_url(content);

UPDATE club SET image_url = pg_temp.to_cdn_url(image_url)
WHERE image_url <> pg_temp.to_cdn_url(image_url);

UPDATE club_activity_photo SET url = pg_temp.to_cdn_url(url)
WHERE url <> pg_temp.to_cdn_url(url);

UPDATE club_post SET image_urls = pg_temp.to_cdn_url(image_urls::text)::jsonb
WHERE image_urls::text <> pg_temp.to_cdn_url(image_urls::text);

UPDATE club_completion SET goal_evidence_urls = pg_temp.to_cdn_url(goal_evidence_urls::text)::jsonb
WHERE goal_evidence_urls::text <> pg_temp.to_cdn_url(goal_evidence_urls::text);

DROP FUNCTION pg_temp.to_cdn_url(TEXT);
