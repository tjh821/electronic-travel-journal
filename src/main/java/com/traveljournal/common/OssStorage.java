package com.traveljournal.common;

import com.aliyun.oss.ClientBuilderConfiguration;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.model.ObjectMetadata;
import jakarta.annotation.PreDestroy;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 阿里云 OSS 存储后端（应用内服务端中转）。
 *
 * <p>所有私有对象以 {@code app.storage.oss.prefix} + 业务相对路径作为 object key 保存。写入时
 * 先落本地镜像再写 OSS，OSS 不可用（无网络、权限不足、限流等）时保持本地写入成功并进入短暂冷却，
 * 冷却结束后自动重试；读取时优先 OSS，失败或对象不存在时回退本地镜像。访问凭证只从环境变量或
 * 本机 key 文件读取，绝不返回前端、不写入日志。</p>
 */
@Component
public class OssStorage {

  private static final Logger log = LoggerFactory.getLogger(OssStorage.class);

  private final boolean enabled;
  private final String bucket;
  private final String endpoint;
  private final String prefix;
  private final int cooldownSec;
  private final OSS client;

  /** Epoch seconds until which OSS calls are skipped after a failure (0 = try now). */
  private volatile long retryAfter = 0L;
  private volatile boolean failureLogged = false;

  public OssStorage(
    @Value("${app.storage.dir:storage}") String storageDir,
    @Value("${app.media.base-url:http://127.0.0.1:8091}") String mediaBaseUrl,
    @Value("${app.storage.oss.enabled:true}") boolean enabled,
    @Value("${app.storage.oss.bucket:shouzhang1}") String bucket,
    @Value("${app.storage.oss.endpoint:https://oss-cn-hangzhou.aliyuncs.com}") String endpoint,
    @Value("${app.storage.oss.prefix:travel-journal/}") String prefix,
    @Value("${app.storage.oss.access-key-id:}") String accessKeyId,
    @Value("${app.storage.oss.access-key-secret:}") String accessKeySecret,
    @Value("${app.storage.oss.key-file:}") String keyFile,
    @Value("${app.storage.oss.connect-timeout-sec:4}") int connectTimeoutSec,
    @Value("${app.storage.oss.socket-timeout-sec:30}") int socketTimeoutSec,
    @Value("${app.storage.oss.retry-cooldown-sec:30}") int cooldownSec
  ) {
    // 现有业务统一经 MediaFiles 访问文件；在这里把 Spring 配置同步给它。
    if (System.getProperty("app.storage.dir") == null && storageDir != null && !storageDir.isBlank()) {
      System.setProperty("app.storage.dir", storageDir.trim());
    }
    if (System.getProperty("app.media.base-url") == null && mediaBaseUrl != null && !mediaBaseUrl.isBlank()) {
      System.setProperty("app.media.base-url", mediaBaseUrl.trim());
    }
    this.bucket = clean(bucket);
    this.endpoint = normalizeEndpoint(clean(endpoint));
    this.prefix = normalizePrefix(prefix);
    this.cooldownSec = Math.max(5, Math.min(600, cooldownSec));
    String id = clean(accessKeyId);
    String secret = clean(accessKeySecret);
    if ((id.isEmpty() || secret.isEmpty()) && keyFile != null && !keyFile.isBlank()) {
      String[] fromFile = readCredentials(keyFile.trim());
      if (id.isEmpty()) id = fromFile[0];
      if (secret.isEmpty()) secret = fromFile[1];
    }
    boolean usable = enabled && !this.bucket.isEmpty() && !this.endpoint.isEmpty() && !id.isEmpty() && !secret.isEmpty();
    OSS built = null;
    if (usable) {
      try {
        ClientBuilderConfiguration cfg = new ClientBuilderConfiguration();
        cfg.setConnectionTimeout(Math.max(1, Math.min(30, connectTimeoutSec)) * 1000);
        cfg.setSocketTimeout(Math.max(5, Math.min(120, socketTimeoutSec)) * 1000);
        cfg.setMaxErrorRetry(0);
        built = new OSSClientBuilder().build(this.endpoint, id, secret, cfg);
      } catch (RuntimeException e) {
        log.warn("OSS client initialization failed ({}); local storage only", e.getClass().getSimpleName());
      }
    }
    this.client = built;
    this.enabled = built != null;
    MediaFiles.install(this);
    if (this.enabled) {
      log.info("OSS storage enabled (bucket={}, endpoint={}, prefix={}); local mirror/fallback active",
        this.bucket, this.endpoint, this.prefix);
    } else {
      log.info("OSS storage disabled or credentials missing; local storage only");
    }
  }

  public boolean enabled() {
    return enabled && client != null;
  }

  /** True while the OSS backend may be attempted (not cooling down after a recent failure). */
  public boolean shouldTry() {
    return enabled() && Data.now() >= retryAfter;
  }

  public String bucket() {
    return bucket;
  }

  public String prefix() {
    return prefix;
  }

  /** Object key for a storage relative path such as {@code private/<tripId>/<id>.png}. */
  public String objectKey(String relative) {
    String rel = relative == null ? "" : relative.replace('\\', '/');
    while (rel.startsWith("/")) rel = rel.substring(1);
    return prefix + rel;
  }

  /**
   * Mirror a local write to OSS. Never throws: local storage is the fallback when OSS is unavailable.
   *
   * @return true when the object was uploaded successfully
   */
  public boolean put(String relative, byte[] bytes, String contentType) {
    if (!shouldTry()) return false;
    try {
      ObjectMetadata meta = new ObjectMetadata();
      meta.setContentLength(bytes.length);
      if (contentType != null && !contentType.isBlank()) meta.setContentType(contentType);
      client.putObject(bucket, objectKey(relative), new ByteArrayInputStream(bytes), meta);
      onSuccess();
      return true;
    } catch (Exception e) {
      onFailure("putObject", e);
      return false;
    }
  }

  /**
   * Fetch an object from OSS, or return null when it is absent/unavailable so callers fall back to
   * the local mirror.
   */
  public byte[] get(String relative) {
    if (!shouldTry()) return null;
    try (InputStream in = client.getObject(bucket, objectKey(relative)).getObjectContent()) {
      byte[] bytes = in.readAllBytes();
      onSuccess();
      return bytes;
    } catch (OSSException e) {
      if ("NoSuchKey".equalsIgnoreCase(e.getErrorCode())) {
        onSuccess();
        return null;
      }
      onFailure("getObject", e);
      return null;
    } catch (Exception e) {
      onFailure("getObject", e);
      return null;
    }
  }

  public boolean exists(String relative) {
    if (!shouldTry()) return false;
    try {
      boolean found = client.doesObjectExist(bucket, objectKey(relative));
      onSuccess();
      return found;
    } catch (Exception e) {
      onFailure("doesObjectExist", e);
      return false;
    }
  }

  /** Best-effort delete from OSS (local delete already happened in MediaFiles.delete). */
  public void delete(String relative) {
    if (!shouldTry()) return;
    try {
      client.deleteObject(bucket, objectKey(relative));
      onSuccess();
    } catch (Exception e) {
      onFailure("deleteObject", e);
    }
  }

  private void onSuccess() {
    retryAfter = 0L;
    if (failureLogged) {
      failureLogged = false;
      log.info("OSS storage is reachable again");
    }
  }

  private void onFailure(String operation, Exception e) {
    retryAfter = Data.now() + cooldownSec;
    if (failureLogged) return;
    failureLogged = true;
    String code = e.getClass().getSimpleName();
    if (e instanceof OSSException oe) {
      code = String.valueOf(oe.getErrorCode());
    }
    String bucketPolicy = e instanceof OSSException oe && oe.getErrorMessage() != null
      && oe.getErrorMessage().contains("ImplicitDeny") ? " (OSS RAM policy denies this action)" : "";
    log.warn("OSS {} failed (code={}){}; local storage fallback active, retry in {}s",
      operation, code, bucketPolicy, cooldownSec);
  }

  @PreDestroy
  public void shutdown() {
    if (client != null) {
      try {
        client.shutdown();
      } catch (Exception ignored) {}
    }
  }

  private static String clean(String s) {
    return s == null ? "" : s.trim();
  }

  private static String normalizeEndpoint(String raw) {
    if (raw.isEmpty()) return "";
    return raw.startsWith("http://") || raw.startsWith("https://") ? raw : "https://" + raw;
  }

  private static String normalizePrefix(String raw) {
    String p = clean(raw).replace('\\', '/');
    while (p.startsWith("/")) p = p.substring(1);
    if (!p.isEmpty() && !p.endsWith("/")) p += "/";
    return p;
  }

  /**
   * Read AccessKey ID / Secret from a local credential file. Supports both {@code Label: value}
   * lines and a label line followed by its value on the next non-empty line. Never logs content.
   */
  static String[] readCredentials(String path) {
    String id = "", secret = "";
    try {
      List<String> lines = Files.readAllLines(Path.of(path), StandardCharsets.UTF_8);
      for (int i = 0; i < lines.size(); i++) {
        String raw = lines.get(i);
        String low = raw.toLowerCase(Locale.ROOT);
        boolean idLabel = low.contains("accesskey id") || low.contains("access key id");
        boolean secretLabel = low.contains("accesskey secret") || low.contains("access key secret");
        if (!idLabel && !secretLabel) continue;
        String value = afterColon(raw);
        if (value.isEmpty()) {
          for (int j = i + 1; j < Math.min(lines.size(), i + 4); j++) {
            String next = lines.get(j).trim();
            if (next.isEmpty()) continue;
            value = stripQuotes(next);
            break;
          }
        }
        if (idLabel && id.isEmpty()) id = value;
        if (secretLabel && secret.isEmpty()) secret = value;
      }
      // A single-line label such as "AccessKey Secret: value" must not be mistaken for the ID.
    } catch (Exception e) {
      log.warn("OSS key file unreadable ({}); OSS disabled unless credentials are provided by environment",
        e.getClass().getSimpleName());
    }
    return new String[] { id, secret };
  }

  private static String afterColon(String line) {
    int a = line.indexOf(':'), b = line.indexOf('：');
    int idx = a < 0 ? b : (b < 0 ? a : Math.min(a, b));
    if (idx < 0) return "";
    return stripQuotes(line.substring(idx + 1).trim());
  }

  private static String stripQuotes(String s) {
    String v = s.trim();
    if (v.length() >= 2 && ((v.startsWith("\"") && v.endsWith("\"")) || (v.startsWith("'") && v.endsWith("'")))) {
      v = v.substring(1, v.length() - 1).trim();
    }
    return v;
  }
}
