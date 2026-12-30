package com.traveljournal.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.traveljournal.common.Data;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Minimal server-side DeepSeek (OpenAI-compatible) chat client.
 *
 * <p>The API key is only read on the server from DEEPSEEK_API_KEY or a local key file and is never
 * logged or returned. All callers must fall back to local deterministic rules when {@link #chatJson}
 * returns null.</p>
 */
@Component
public class DeepSeekClient {

  private static final Logger log = LoggerFactory.getLogger(DeepSeekClient.class);
  private static final Pattern SK = Pattern.compile("sk-[A-Za-z0-9_-]{16,}");
  private static volatile DeepSeekClient instance;

  private final String apiKey;
  private final String baseUrl;
  private final String model;
  private final boolean enabled;
  private final int timeoutSec;
  private final HttpClient http;

  public DeepSeekClient(
    @Value("${app.ai.deepseek.api-key:}") String apiKey,
    @Value("${app.ai.deepseek.key-file:}") String keyFile,
    @Value("${app.ai.deepseek.base-url:https://api.deepseek.com}") String baseUrl,
    @Value("${app.ai.deepseek.model:deepseek-chat}") String model,
    @Value("${app.ai.deepseek.enabled:true}") boolean enabled,
    @Value("${app.ai.deepseek.timeout-sec:25}") int timeoutSec
  ) {
    String resolved = apiKey == null ? "" : apiKey.trim();
    if (resolved.isEmpty() && keyFile != null && !keyFile.isBlank()) {
      resolved = readKeyFile(keyFile.trim());
    }
    this.apiKey = resolved;
    this.baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://api.deepseek.com" : baseUrl.trim();
    this.model = model == null || model.isBlank() ? "deepseek-chat" : model.trim();
    this.enabled = enabled;
    this.timeoutSec = Math.max(5, Math.min(90, timeoutSec));
    this.http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(Math.min(6, this.timeoutSec)))
      .build();
    instance = this;
    if (this.enabled && !this.apiKey.isEmpty()) {
      log.info("DeepSeek AI enabled (model={})", this.model);
    } else {
      log.info("DeepSeek AI disabled; local rule fallback is active");
    }
  }

  public static DeepSeekClient get() {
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
        if (!line.toLowerCase().contains("deepseek")) continue;
        Matcher same = SK.matcher(line);
        if (same.find()) return same.group();
        for (int j = i + 1; j < Math.min(lines.size(), i + 4); j++) {
          String next = lines.get(j).trim();
          if (next.isEmpty()) continue;
          Matcher m = SK.matcher(next);
          if (m.find()) return m.group();
          break;
        }
      }
      log.warn("DeepSeek key file has no DeepSeek key entry; local rule fallback is active");
    } catch (Exception e) {
      log.warn("DeepSeek key file unreadable ({}); local rule fallback is active", e.getClass().getSimpleName());
    }
    return "";
  }

  /**
   * Ask the model for a JSON object. Returns null on any configuration, transport, HTTP or parsing
   * problem so callers can keep using their deterministic rules.
   */
  public ObjectNode chatJson(String system, String user, int maxTokens, double temperature) {
    if (!available()) return null;
    try {
      ObjectNode req = Data.JSON.createObjectNode();
      req.put("model", model);
      req.put("stream", false);
      req.put("temperature", temperature);
      req.put("max_tokens", Math.max(32, Math.min(4000, maxTokens)));
      ArrayNode messages = req.putArray("messages");
      ObjectNode sys = messages.addObject();
      sys.put("role", "system");
      sys.put("content", system);
      ObjectNode usr = messages.addObject();
      usr.put("role", "user");
      usr.put("content", user);
      ObjectNode format = req.putObject("response_format");
      format.put("type", "json_object");

      String url = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
      HttpRequest request = HttpRequest.newBuilder(URI.create(url + "/chat/completions"))
        .timeout(Duration.ofSeconds(timeoutSec))
        .header("Content-Type", "application/json")
        .header("Authorization", "Bearer " + apiKey)
        .POST(HttpRequest.BodyPublishers.ofString(Data.JSON.writeValueAsString(req), StandardCharsets.UTF_8))
        .build();
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      if (response.statusCode() != 200) {
        log.warn("DeepSeek request returned HTTP {}; using rule fallback", response.statusCode());
        return null;
      }
      JsonNode body = Data.JSON.readTree(response.body());
      String content = body.path("choices").path(0).path("message").path("content").asText("").trim();
      content = stripFence(content);
      int first = content.indexOf('{');
      int last = content.lastIndexOf('}');
      if (first < 0 || last <= first) {
        log.warn("DeepSeek response was not JSON; using rule fallback");
        return null;
      }
      JsonNode parsed = Data.JSON.readTree(content.substring(first, last + 1));
      if (parsed instanceof ObjectNode obj) {
        log.debug("DeepSeek request ok (prompt_tokens={}, completion_tokens={})",
          body.at("/usage/prompt_tokens").asInt(), body.at("/usage/completion_tokens").asInt());
        return obj;
      }
    } catch (Exception e) {
      log.warn("DeepSeek request failed ({}: {}); using rule fallback", e.getClass().getSimpleName(), e.getMessage());
    }
    return null;
  }

  private static String stripFence(String content) {
    String c = content.trim();
    if (!c.startsWith("```")) return c;
    int lineEnd = c.indexOf('\n');
    if (lineEnd > 0) c = c.substring(lineEnd + 1).trim();
    if (c.endsWith("```")) c = c.substring(0, c.length() - 3).trim();
    return c;
  }
}
