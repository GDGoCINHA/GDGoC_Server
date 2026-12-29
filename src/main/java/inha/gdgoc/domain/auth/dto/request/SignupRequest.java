package inha.gdgoc.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class SignupRequest {
    /** 로그인 때 받은 구글 ID 토큰. 구글 식별자·이메일·사진은 여기서만 읽는다. */
    @NotBlank
    private String idToken;
    @NotBlank
    private String name;
    @NotBlank
    private String studentId;
    @NotBlank
    private String phoneNumber;
    @NotBlank
    private String major;
}