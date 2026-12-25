package com.traveljournal.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** 为每个 HTTP 请求在控制台打印一行摘要；只记录元数据，不记录请求体、响应体或令牌。 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLogFilter extends OncePerRequestFilter {

  private static final Logger log = LoggerFactory.getLogger(
    RequestLogFilter.class
  );

  @Override
  protected void doFilterInternal(
    HttpServletRequest request,
    HttpServletResponse response,
    FilterChain chain
  ) throws ServletException, IOException {
    long start = System.nanoTime();
    String traceId = request.getHeader("X-Request-Id");
    traceId =
      traceId == null || traceId.isBlank()
        ? "-"
        : traceId.replaceAll("[\\r\\n]", "_");
    try {
      chain.doFilter(request, response);
    } finally {
      long elapsedMs = (System.nanoTime() - start) / 1_000_000;
      log.info(
        "{} {} -> {} ({} ms) traceId={}",
        request.getMethod(),
        request.getRequestURI(),
        response.getStatus(),
        elapsedMs,
        traceId
      );
    }
  }
}
