package com.traveljournal.map.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.traveljournal.common.Data;
import com.traveljournal.common.Data.Fault;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Server-side AMap (高德 Web 服务) REST client. The key is loaded from configuration or a local
 * key file and never logged or returned to clients. Transport errors/timeouts are retried a couple
 * of times, then mapped to the contract error codes 51002/51003/51004.
 */
@Component
public class AmapClient {

  private static final Logger log = LoggerFactory.getLogger(AmapClient.class);
  private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{20,}");
  private static final Set<String> RATE_LIMIT_CODES = Set.of(
    "10003", "10004", "10014", "10019", "10020", "10021", "10044"
  );
  private static volatile AmapClient instance;

  private final String apiKey;
  private final String baseUrl;
  private final boolean enabled;
  private final int timeoutSec;
  private final long minIntervalMs;
  private long lastCallAt;
  private final HttpClient http;

  public AmapClient(
    @Value("${app.map.amap.api-key:}") String apiKey,
    @Value("${app.map.amap.key-file:}") String keyFile,
    @Value("${app.map.amap.base-url:https://restapi.amap.com}") String baseUrl,
    @Value("${app.map.amap.enabled:true}") boolean enabled,
    @Value("${app.map.amap.timeout-sec:8}") int timeoutSec,
    @Value("${app.map.amap.min-interval-ms:350}") long minIntervalMs,
    @Value("${app.map.amap.proxy:}") String proxy
  ) {
    String resolved = apiKey == null ? "" : apiKey.trim();
    if (resolved.isEmpty() && keyFile != null && !keyFile.isBlank()) {
      resolved = readKeyFile(keyFile.trim());
    }
    this.apiKey = resolved;
    this.baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://restapi.amap.com" : baseUrl.trim();
    this.enabled = enabled;
    this.timeoutSec = Math.max(3, Math.min(30, timeoutSec));
    this.minIntervalMs = Math.max(0, Math.min(5000, minIntervalMs));
    HttpClient.Builder builder = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(Math.min(4, this.timeoutSec)));
    String p = proxy == null ? "" : proxy.trim();
    if (!p.isEmpty()) {
      try {
        URI u = URI.create(p);
        if (u.getHost() != null && u.getPort() > 0) {
          builder.proxy(ProxySelector.of(new InetSocketAddress(u.getHost(), u.getPort())));
        }
      } catch (Exception e) {
        log.warn("AMAP proxy configuration ignored ({})", e.getClass().getSimpleName());
      }
    }
    this.http = builder.build();
    instance = this;
    if (this.enabled && !this.apiKey.isEmpty()) {
      log.info("AMap Web Service enabled (base={})", this.baseUrl);
    } else {
      log.info("AMap key not configured; local deterministic map fallback is active");
    }
  }

  public static AmapClient get() {
    return instance;
  }

  public boolean available() {
    return enabled && !apiKey.isEmpty();
  }

  private static String readKeyFile(String path) {
    try {
      List<String> lines = Files.readAllLines(Path.of(path), StandardCharsets.UTF_8);
      for (int i = 0; i < lines.size(); i++) {
        String line = lines.get(i);
        String low = line.toLowerCase();
        if (!line.contains("高德") && !low.contains("amap") && !low.contains("gaode")) continue;
        Matcher same = TOKEN.matcher(line);
        if (same.find()) return same.group();
        for (int j = i + 1; j < Math.min(lines.size(), i + 4); j++) {
          String next = lines.get(j).trim();
          if (next.isEmpty()) continue;
          Matcher m = TOKEN.matcher(next);
          if (m.find()) return m.group();
          break;
        }
      }
      log.warn("AMap key file has no AMap entry; local map fallback is active");
    } catch (Exception e) {
      log.warn("AMap key file unreadable ({}); local map fallback is active", e.getClass().getSimpleName());
    }
    return "";
  }

  private static String encode(String s) {
    return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
  }

  /**
   * Call an AMap REST path. Returns the parsed JSON object on success; throws Fault(51002/51003/
   * 51004) otherwise.
   */
  public ObjectNode call(String path, Map<String, String> query) {
    if (!available()) throw new Fault(51003);
    StringBuilder url = new StringBuilder(baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl);
    url.append(path).append('?');
    boolean first = true;
    for (Map.Entry<String, String> e : query.entrySet()) {
      if (e.getValue() == null || e.getValue().isEmpty()) continue;
      if (!first) url.append('&');
      first = false;
      url.append(encode(e.getKey())).append('=').append(encode(e.getValue()));
    }
    if (!first) url.append('&');
    url.append("key=").append(encode(apiKey));
    HttpRequest request = HttpRequest.newBuilder(URI.create(url.toString()))
      .timeout(Duration.ofSeconds(timeoutSec))
      .header("Accept", "application/json")
      .GET()
      .build();
    Exception last = null;
    for (int attempt = 0; attempt < 3; attempt++) {
      try {
        pace();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int status = response.statusCode();
        if (status == 429) {
          last = new IOException("HTTP 429");
          if (attempt < 2) { pauseRate(attempt); continue; }
          throw new Fault(51002, 20);
        }
        if (status >= 500) {
          last = new IOException("HTTP " + status);
          if (attempt < 2) { pause(attempt); continue; }
          throw new Fault(51003);
        }
        if (status != 200) {
          log.warn("AMap {} returned HTTP {}", path, status);
          throw new Fault(51003);
        }
        JsonNode parsed = Data.JSON.readTree(response.body());
        if (!(parsed instanceof ObjectNode)) throw new Fault(51003);
        ObjectNode obj = (ObjectNode) parsed;
        String infoCode = obj.path("infocode").asText("");
        if (RATE_LIMIT_CODES.contains(infoCode)) {
          log.warn("AMap {} rate limited (infocode={}) attempt={}", path, infoCode, attempt + 1);
          if (attempt < 2) { pauseRate(attempt); continue; }
          throw new Fault(51002, 30);
        }
        boolean ok = "1".equals(obj.path("status").asText())
          || ("0".equals(obj.path("errcode").asText("")) && obj.has("data"));
        if (!ok) {
          log.warn("AMap {} rejected (status={}, info={}, infocode={})", path,
            obj.path("status").asText(""), obj.path("info").asText(""), infoCode);
          throw new Fault(51003);
        }
        return obj;
      } catch (Fault f) {
        throw f;
      } catch (HttpTimeoutException e) {
        last = e;
        if (attempt < 2) { pause(attempt); continue; }
        throw new Fault(51004);
      } catch (IOException e) {
        last = e;
        if (attempt < 2) { pause(attempt); continue; }
        log.warn("AMap {} request failed ({}): {}", path, e.getClass().getSimpleName(), e.getMessage());
        throw new Fault(51003);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new Fault(51003);
      }
    }
    if (last instanceof HttpTimeoutException) throw new Fault(51004);
    throw new Fault(51003);
  }

  private static void pause(int attempt) {
    try {
      Thread.sleep(150L * (attempt + 1));
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  /** Minimum spacing between outbound AMap requests so a low-QPS personal key is not throttled. */
  private void pace() {
    if (minIntervalMs <= 0) return;
    synchronized (this) {
      long now = System.currentTimeMillis();
      long wait = lastCallAt + minIntervalMs - now;
      if (wait > 0) {
        try { Thread.sleep(wait); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
      }
      lastCallAt = System.currentTimeMillis();
    }
  }

  private static void pauseRate(int attempt) {
    try {
      Thread.sleep(900L * (attempt + 1));
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
