package inha.gdgoc.domain.semester.exception;

import inha.gdgoc.global.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum SemesterErrorCode implements ErrorCode {

    // 400 BAD REQUEST
    INVALID_NEXT_SEMESTER(HttpStatus.BAD_REQUEST, "바로 다음 학기로만 전환할 수 있습니다."),
    INVALID_STAFF(HttpStatus.BAD_REQUEST, "운영진으로 지정할 수 없는 사람이 있습니다. 지정한 명단을 다시 확인해 주세요."),
    INVALID_PREVIOUS_ROLE(HttpStatus.BAD_REQUEST, "이전 역할을 지정할 수 없는 사람이 있습니다. 미리보기를 새로고침해 주세요."),

    // 404 NOT FOUND
    SEMESTER_NOT_FOUND(HttpStatus.NOT_FOUND, "학기를 찾을 수 없습니다."),

    // 409 CONFLICT
    SEMESTER_CLOSED(HttpStatus.CONFLICT, "지난 학기 정보는 수정할 수 없습니다."),
    SEMESTER_ALREADY_CHANGED(HttpStatus.CONFLICT, "이미 전환되었거나 현재 학기가 다릅니다. 새로고침한 뒤 다시 확인해 주세요.");

    private final HttpStatus status;
    private final String message;
}
