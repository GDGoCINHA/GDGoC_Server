package inha.gdgoc.domain.recruit.form.dto;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * 지원서에 붙은 파일 하나. 지원서에는 S3 키만 저장한다.
 *
 * @param id 이 지원서 안에서 파일을 가리키는 값. 키에는 올린 사람의 번호가 들어 있어 그대로 내보내지 않는다
 * @param url 짧은 서명 주소. 파일을 id 로 여는 화면이 모두 배포되면 없앤다 (#454)
 * @param externalUrl 우리 버킷에 없는 옛 파일의 주소. 우리가 전달할 수 없어 링크로만 연다. 보통은 null
 */
public record RecruitAnswerFile(String id, String name, String url, String externalUrl) {

    private static final int ID_BYTES = 16;

    /** 키의 파일 이름 앞에는 겹치지 않게 UUID 와 붙임표가 붙는다. */
    private static final Pattern KEY_NAME_PREFIX = Pattern.compile("^[0-9a-fA-F-]{36}-(?=.)");

    /** @param stored S3 키, 또는 과거 데이터처럼 전체 URL */
    public static RecruitAnswerFile of(String stored, String url, boolean external) {
        return new RecruitAnswerFile(idOf(stored), nameOf(stored), url, external ? stored : null);
    }

    public static String idOf(String stored) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(stored.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, ID_BYTES);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("모든 자바 실행 환경에 SHA-256 이 있다", e);
        }
    }

    /** 저장된 값에서 올린 파일의 이름만 꺼낸다. */
    public static String nameOf(String stored) {
        String path = stored;
        if (stored.startsWith("http://") || stored.startsWith("https://")) {
            path = decode(stored.split("[?#]", 2)[0]);
        }
        String fileName = KEY_NAME_PREFIX.matcher(path.substring(path.lastIndexOf('/') + 1)).replaceFirst("");
        // macOS 는 한글 파일명을 자모로 풀어서 보낸다. 합쳐 두지 않으면 일부 화면에서 글자가 흩어진다.
        return Normalizer.normalize(fileName, Normalizer.Form.NFC);
    }

    private static String decode(String path) {
        try {
            return URLDecoder.decode(path.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return path;
        }
    }
}
