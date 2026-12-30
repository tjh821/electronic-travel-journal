package com.traveljournal.common.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 全局跨域配置；来源和请求头可通过 application.yml 或环境变量覆盖。 */
@Component
@ConfigurationProperties(prefix = "app.cors")
public class CorsProperties {

  private List<String> allowedOrigins = new ArrayList<>(
    List.of("http://localhost:5173", "http://127.0.0.1:5173")
  );
  private List<String> allowedHeaders = new ArrayList<>(
    List.of(
      "Authorization",
      "Content-Type",
      "Accept",
      "Accept-Language",
      "Cache-Control",
      "X-Request-Id",
      "X-Client",
      "X-Device-Id",
      "X-API-Version",
      "Idempotency-Key"
    )
  );
  private boolean allowCredentials = false;
  private long maxAge = 3600;

  public List<String> getAllowedOrigins() {
    return allowedOrigins;
  }

  public void setAllowedOrigins(List<String> allowedOrigins) {
    this.allowedOrigins = allowedOrigins;
  }

  public List<String> getAllowedHeaders() {
    return allowedHeaders;
  }

  public void setAllowedHeaders(List<String> allowedHeaders) {
    this.allowedHeaders = allowedHeaders;
  }

  public boolean isAllowCredentials() {
    return allowCredentials;
  }

  public void setAllowCredentials(boolean allowCredentials) {
    this.allowCredentials = allowCredentials;
  }

  public long getMaxAge() {
    return maxAge;
  }

  public void setMaxAge(long maxAge) {
    this.maxAge = maxAge;
  }
}
