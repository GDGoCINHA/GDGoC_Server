package inha.gdgoc.domain.user.entity;

import inha.gdgoc.domain.user.enums.SnsType;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class SocialUrls implements Serializable {
    private SnsType snsType;
    private String url;
}
