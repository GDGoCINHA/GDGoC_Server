package inha.gdgoc.global.config.s3;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties("app.s3")
public class S3Properties {
  private String bucket;

  /** 공개 파일을 읽는 CDN 주소. 비어 있으면 S3 주소를 그대로 쓴다. */
  private String publicBaseUrl;
}
