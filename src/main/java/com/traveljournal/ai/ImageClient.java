package com.traveljournal.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.traveljournal.common.Data;
import com.traveljournal.common.Data.Fault;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Real image generation adapters. Default provider is Seedream 5.5 (Volcengine Ark); MiniMax
 * H3-Image can be selected explicitly with provider=minimax (doubao is accepted as a legacy alias
 * of seedream). Keys are read on the server only and never logged or returned.
 */
@Component
public class ImageClient {

  private static final Logger log = LoggerFactory.getLogger(ImageClient.class);
  private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{20,}");
  private static final Pattern SK = Pattern.compile("sk-[A-Za-z0-9_-]{16,}");
  private static volatile ImageClient instance;

  private final String defaultProvider;
  private final boolean seedEnabled;
  private final String seedKey;
  private final String seedBase;
  private final String seedModel;
  private final String seedSize;
  private final int seedTimeout;
  private final boolean mmEnabled;
  private final String mmKey;
  private final String mmBase;
  private final String mmModel;
  private final String mmSize;
  private final int mmTimeout;
  private final HttpClient http;

  public static class Result {
    public String provider;
    public byte[] bytes;
    public String mimeType;
    public String ext;
    public int width;
    public int height;
  }

  public ImageClient(
    @Value("${app.image.default-provider:seedream}") String defaultProvider,
    @Value("${app.image.seedream.enabled:true}") boolean seedEnabled,
    @Value("${app.image.seedream.api-key:}") String seedApiKey,
    @Value("${app.image.seedream.key-file:}") String seedKeyFile,
    @Value("${app.image.seedream.base-url:https://ark.cn-beijing.volces.com/api/v3}") String seedBase,
    @Value("${app.image.seedream.model:doubao-seedream-5-5-261028}") String seedModel,
    @Value("${app.image.seedream.size:2K}") String seedSize,
    @Value("${app.image.seedream.timeout-sec:180}") int seedTimeout,
    @Value("${app.image.minimax.enabled:true}") boolean mmEnabled,
    @Value("${app.image.minimax.api-key:}") String mmApiKey,
    @Value("${app.image.minimax.key-file:}") String mmKeyFile,
    @Value("${app.image.minimax.base-url:https://api.minimax.cn}") String mmBase,
    @Value("${app.image.minimax.model:MiniMax-H3-Image}") String mmModel,
    @Value("${app.image.minimax.size:1024x1024}") String mmSize,
    @Value("${app.image.minimax.timeout-sec:180}") int mmTimeout
  ) {
    this.defaultProvider = canonical(defaultProvider == null || defaultProvider.isBlank() ? "seedream" : defaultProvider);
    this.seedEnabled = seedEnabled;
    String sk = seedApiKey == null ? "" : seedApiKey.trim();
    if (sk.isEmpty() && seedKeyFile != null && !seedKeyFile.isBlank()) {
      sk = readKeyFile(seedKeyFile.trim(), "seedream");
    }
    this.seedKey = sk;
    this.seedBase = trimSlash(seedBase == null || seedBase.isBlank() ? "https://ark.cn-beijing.volces.com/api/v3" : seedBase.trim());
    this.seedModel = seedModel == null || seedModel.isBlank() ? "doubao-seedream-5-5-261028" : seedModel.trim();
    this.seedSize = seedSize == null || seedSize.isBlank() ? "2K" : seedSize.trim();
    this.seedTimeout = Math.max(30, Math.min(300, seedTimeout));
    this.mmEnabled = mmEnabled;
    String mk = mmApiKey == null ? "" : mmApiKey.trim();
    if (mk.isEmpty() && mmKeyFile != null && !mmKeyFile.isBlank()) {
      mk = readKeyFile(mmKeyFile.trim(), "minimax");
    }
    this.mmKey = mk;
    this.mmBase = trimSlash(mmBase == null || mmBase.isBlank() ? "https://api.minimax.cn" : mmBase.trim());
    this.mmModel = mmModel == null || mmModel.isBlank() ? "MiniMax-H3-Image" : mmModel.trim();
    this.mmSize = mmSize == null || mmSize.isBlank() ? "1024x1024" : mmSize.trim();
    this.mmTimeout = Math.max(30, Math.min(600, mmTimeout));
    this.http = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(10))
      .followRedirects(HttpClient.Redirect.NORMAL)
      .build();
    instance = this;
    log.info("Image providers: default={}, seedream={}, minimax={}",
      this.defaultProvider, this.seedEnabled && !this.seedKey.isEmpty() ? "enabled" : "off",
      this.mmEnabled && !this.mmKey.isEmpty() ? "enabled" : "off");
  }

  public static ImageClient get() {
    return instance;
  }

  private static String trimSlash(String s) {
    return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
  }

  private static String canonical(String raw) {
    String p = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    if (p.equals("doubao") || p.equals("seedream")) return "seedream";
    if (p.equals("minimax")) return "minimax";
    return p;
  }

  /** Resolve the requested alias; blank means the configured default (Seedream 5.5). */
  public String normalizeProvider(String requested) {
    if (requested == null || requested.isBlank()) return canonical(defaultProvider);
    return canonical(requested);
  }

  public boolean available(String provider) {
    String p = canonical(provider);
    if ("seedream".equals(p)) return seedEnabled && !seedKey.isEmpty();
    if ("minimax".equals(p)) return mmEnabled && !mmKey.isEmpty();
    return false;
  }

  private static String readKeyFile(String path, String provider) {
    try {
      List<String> lines = Files.readAllLines(Path.of(path), StandardCharsets.UTF_8);
      for (int i = 0; i < lines.size(); i++) {
        String line = lines.get(i);
        String low = line.toLowerCase(Locale.ROOT);
        boolean label = "seedream".equals(provider)
          ? (low.contains("seedream") || low.contains("ark") || line.contains("火山") || line.contains("方舟"))
          : (low.contains("minimax") || low.contains("海螺"));
        if (!label) continue;
        String candidate = line;
        String token = tokenFrom(candidate, provider);
        if (token != null) return token;
        for (int j = i + 1; j < Math.min(lines.size(), i + 4); j++) {
          String next = lines.get(j).trim();
          if (next.isEmpty()) continue;
          token = tokenFrom(next, provider);
          if (token != null) return token;
          break;
        }
      }
      log.warn("No {} key entry found in key file; provider disabled", provider);
    } catch (Exception e) {
      log.warn("{} key file unreadable ({}); provider disabled", provider, e.getClass().getSimpleName());
    }
    return "";
  }

  private static String tokenFrom(String line, String provider) {
    if ("minimax".equals(provider)) {
      Matcher m = SK.matcher(line);
      if (m.find()) return m.group();
    }
    if ("seedream".equals(provider)) {
      Matcher ark = Pattern.compile("ark-[A-Za-z0-9_-]{10,}").matcher(line);
      if (ark.find()) return ark.group();
    }
    Matcher m = TOKEN.matcher(line);
    return m.find() ? m.group() : null;
  }

  public Result generate(String provider, String mode, String prompt, byte[] refBytes, String refMime) {
    String p = canonical(provider);
    if (!available(p)) throw new Fault(60009);
    return "minimax".equals(p) ? minimax(mode, prompt, refBytes, refMime) : seedream(mode, prompt, refBytes, refMime);
  }

  private static String styledPrompt(String prompt) {
    String p = prompt == null ? "" : prompt.trim();
    if (p.contains("水彩")) return p;
    return p + "，淡彩水彩旅行手帐插画风格";
  }

  private static String dataUrl(byte[] bytes, String mime) {
    String m = mime == null || mime.isBlank() ? "image/png" : mime;
    return "data:" + m + ";base64," + Base64.getEncoder().encodeToString(bytes);
  }

  private Result seedream(String mode, String prompt, byte[] refBytes, String refMime) {
    ObjectNode payload = Data.JSON.createObjectNode();
    payload.put("model", seedModel);
    payload.put("prompt", styledPrompt(prompt));
    payload.put("size", seedSize);
    payload.put("output_format", "png");
    payload.put("response_format", "url");
    payload.put("watermark", false);
    if ("image_to_image".equals(mode)) {
      if (refBytes == null) throw new Fault(60008);
      payload.put("image", dataUrl(refBytes, refMime));
    }
    String response = postJson(seedBase + "/images/generations", seedKey, payload, seedTimeout, "seedream");
    Result result = decodeImage(response, "seedream");
    return result;
  }

  private Result minimax(String mode, String prompt, byte[] refBytes, String refMime) {
    ObjectNode payload = Data.JSON.createObjectNode();
    payload.put("model", mmModel);
    payload.put("prompt", styledPrompt(prompt));
    payload.put("n", 1);
    payload.put("response_format", "url");
    payload.put("output_format", "png");
    payload.put("size", mmSize);
    boolean edit = "image_to_image".equals(mode);
    String path = edit ? "/v1/images/edits" : "/v1/images/generations";
    if (edit) {
      if (refBytes == null) throw new Fault(60008);
      ArrayNode images = payload.putArray("images");
      images.addObject().put("image_url", dataUrl(refBytes, refMime));
    }
    String response = postJson(mmBase + path, mmKey, payload, mmTimeout, "minimax");
    return decodeImage(response, "minimax");
  }

  private String postJson(String url, String key, ObjectNode payload, int timeoutSec, String provider) {
    try {
      HttpRequest req = HttpRequest.newBuilder(URI.create(url))
        .timeout(Duration.ofSeconds(timeoutSec))
        .header("Content-Type", "application/json")
        .header("Authorization", "Bearer " + key)
        .POST(HttpRequest.BodyPublishers.ofString(Data.JSON.writeValueAsString(payload), StandardCharsets.UTF_8))
        .build();
      HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      int status = resp.statusCode();
      if (status != 200) {
        String errorText = "";
        try {
          JsonNode err = Data.JSON.readTree(resp.body());
          errorText = err.path("error").path("code").asText("") + " " + err.path("error").path("message").asText("");
          if (errorText.isBlank()) errorText = err.path("base_resp").path("status_msg").asText("");
        } catch (Exception ignored) {}
        log.warn("{} image request failed HTTP {} {}", provider, status, errorText.length() > 200 ? errorText.substring(0, 200) : errorText);
        String low = errorText.toLowerCase(Locale.ROOT);
        if (status == 422 || low.contains("sensitive") || low.contains("content") || low.contains("safety") || low.contains("moderation")) {
          throw new Fault(60010);
        }
        throw new Fault(60001);
      }
      return resp.body();
    } catch (Fault f) {
      throw f;
    } catch (HttpTimeoutException e) {
      log.warn("{} image request timed out", provider);
      throw new Fault(60001);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new Fault(60001);
    } catch (Exception e) {
      log.warn("{} image request error ({}): {}", provider, e.getClass().getSimpleName(),
        e.getMessage() == null ? "" : (e.getMessage().length() > 160 ? e.getMessage().substring(0, 160) : e.getMessage()));
      throw new Fault(60001);
    }
  }

  private Result decodeImage(String response, String provider) {
    try {
      JsonNode root = Data.JSON.readTree(response);
      JsonNode item = root.path("data").path(0);
      String url = item.path("url").asText("").trim();
      String b64 = item.path("b64_json").asText("").trim();
      byte[] bytes = null;
      if (!url.isEmpty()) {
        bytes = download(url, provider);
      } else if (!b64.isEmpty()) {
        bytes = Base64.getDecoder().decode(b64);
      }
      if (bytes == null || bytes.length < 64) throw new Fault(60001);
      Result r = new Result();
      r.provider = provider;
      r.bytes = bytes;
      if (bytes.length >= 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
        r.ext = "png";
        r.mimeType = "image/png";
      } else if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
        r.ext = "jpg";
        r.mimeType = "image/jpeg";
      } else if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F' && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
        r.ext = "webp";
        r.mimeType = "image/webp";
      } else {
        log.warn("{} returned an unsupported image signature", provider);
        throw new Fault(60001);
      }
      r.width = 1024;
      r.height = 1024;
      try {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
        if (img != null) {
          r.width = img.getWidth();
          r.height = img.getHeight();
        }
      } catch (Exception ignored) {}
      log.info("{} image generated ({} bytes, {}x{})", provider, bytes.length, r.width, r.height);
      return r;
    } catch (Fault f) {
      throw f;
    } catch (Exception e) {
      log.warn("{} image response parse failed ({})", provider, e.getClass().getSimpleName());
      throw new Fault(60001);
    }
  }

  private byte[] download(String url, String provider) {
    for (int attempt = 0; attempt < 3; attempt++) {
      try {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
          .timeout(Duration.ofSeconds(60))
          .GET()
          .build();
        HttpResponse<byte[]> resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() == 200) return resp.body();
        log.warn("{} image download HTTP {}", provider, resp.statusCode());
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new Fault(60001);
      } catch (Exception e) {
        log.warn("{} image download failed ({})", provider, e.getClass().getSimpleName());
      }
      if (attempt < 2) {
        try { Thread.sleep(500L * (attempt + 1)); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new Fault(60001); }
      }
    }
    throw new Fault(60001);
  }
}
