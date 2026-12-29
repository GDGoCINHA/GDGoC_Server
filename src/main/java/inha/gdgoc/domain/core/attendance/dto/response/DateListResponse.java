// DateListResponse.java
package inha.gdgoc.domain.core.attendance.dto.response;

import inha.gdgoc.domain.recruit.member.enums.AdmissionSemester;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class DateListResponse {
    private List<String> dates;
    private AdmissionSemester semester;
    /** 지난 학기면 false. 날짜와 출석을 고칠 수 없다. */
    private boolean editable;
}