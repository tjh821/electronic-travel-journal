package com.traveljournal.common.config;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 全局 CORS 配置。预检请求由 Spring MVC 在进入 Controller（也就是本项目 JWT 鉴权）
 * 之前直接应答；不修改现有登录、会话或鉴权逻辑。
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

  private static final List<String> ALLOWED_METHODS = List.of(
    "GET",
    "POST",
    "PUT",
    "DELETE",
    "PATCH",
    "OPTIONS"
  );
  private static final List<String> EXPOSED_HEADERS = List.of("Retry-After");

  private final List<String> allowedOrigins;
  private final List<String> allowedHeaders;
  private final boolean allowCredentials;
  private final long maxAge;

  public CorsConfig(CorsProperties properties) {
    this.allowedOrigins = normalize(
      properties.getAllowedOrigins(),
      "app.cors.allowed-origins",
      true
    );
    this.allowedHeaders = normalize(
      properties.getAllowedHeaders(),
      "app.cors.allowed-headers",
      false
    );
    this.allowCredentials = properties.isAllowCredentials();
    this.maxAge = properties.getMaxAge();
    if (maxAge < 0) {
      throw new IllegalStateException("app.cors.max-age must be >= 0");
    }
    if (
      allowCredentials &&
      allowedOrigins.stream().anyMatch(origin -> origin.contains("*"))
    ) {
      throw new IllegalStateException(
        "app.cors.allowed-origins must list explicit origins (no '*') when app.cors.allow-credentials=true"
      );
    }
  }

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    registry
      .addMapping("/**")
      .allowedOrigins(allowedOrigins.toArray(String[]::new))
      .allowedMethods(ALLOWED_METHODS.toArray(String[]::new))
      .allowedHeaders(allowedHeaders.toArray(String[]::new))
      .exposedHeaders(EXPOSED_HEADERS.toArray(String[]::new))
      .allowCredentials(allowCredentials)
      .maxAge(maxAge);
  }

  private static List<String> normalize(
    List<String> values,
    String key,
    boolean origin
  ) {
    if (values == null) {
      throw new IllegalStateException(key + " must not be empty");
    }
    Set<String> normalized = new LinkedHashSet<>();
    for (String value : values) {
      if (value == null) continue;
      String item = value.trim();
      if (origin && !"*".equals(item)) {
        while (item.endsWith("/")) {
          item = item.substring(0, item.length() - 1);
        }
      }
      if (!item.isEmpty()) normalized.add(item);
    }
    if (normalized.isEmpty()) {
      throw new IllegalStateException(key + " must not be empty");
    }
    return List.copyOf(normalized);
  }
}
