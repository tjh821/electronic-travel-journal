package com.traveljournal.common;

import static com.traveljournal.common.Data.*;

import java.io.IOException;
import java.nio.file.*;

/**
 * Private object storage facade used by uploads, previews, generated images and exports.
 *
 * <p>Local disk always receives a mirror copy, so it remains the fallback when Aliyun OSS is
 * unavailable. When {@link OssStorage} is installed and enabled, writes are additionally sent to
 * OSS and reads prefer OSS before falling back to the local mirror.</p>
 */
public final class MediaFiles {
  private MediaFiles() {}

  private static volatile OssStorage oss;

  public static void install(OssStorage storage) {
    oss = storage;
  }

  public static OssStorage oss() {
    return oss;
  }

  public static Path root() {
    return Paths.get(System.getProperty("app.storage.dir", "storage")).toAbsolutePath().normalize();
  }

  public static String base() {
    return System.getProperty("app.media.base-url", "http://127.0.0.1:8091");
  }

  public static Path resolve(String relative) {
    Path p = root().resolve(relative).normalize();
    check(p.startsWith(root()), 10001);
    return p;
  }

  public static void write(String relative, byte[] bytes) {
    try {
      Path p = resolve(relative);
      Files.createDirectories(p.getParent());
      Files.write(p, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
    OssStorage storage = oss;
    if (storage != null && storage.enabled()) {
      storage.put(relative, bytes, contentType(relative));
    }
  }

  public static byte[] read(String relative) {
    OssStorage storage = oss;
    if (storage != null && storage.enabled()) {
      byte[] remote = storage.get(relative);
      if (remote != null) return remote;
    }
    try {
      return Files.readAllBytes(resolve(relative));
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  public static boolean exists(String relative) {
    if (Files.isRegularFile(resolve(relative))) return true;
    OssStorage storage = oss;
    return storage != null && storage.enabled() && storage.exists(relative);
  }

  public static void delete(String relative) {
    try {
      Files.deleteIfExists(resolve(relative));
    } catch (IOException ignored) {}
    OssStorage storage = oss;
    if (storage != null && storage.enabled()) storage.delete(relative);
  }

  public static String mediaUrl(String materialId, String owner, String token, long expires) {
    return base() + "/media/" + materialId + "?owner=" + owner + "&token=" + token + "&expires=" + expires;
  }

  private static String contentType(String relative) {
    String rel = relative == null ? "" : relative.toLowerCase(java.util.Locale.ROOT);
    if (rel.endsWith(".png")) return "image/png";
    if (rel.endsWith(".jpg") || rel.endsWith(".jpeg")) return "image/jpeg";
    if (rel.endsWith(".webp")) return "image/webp";
    if (rel.endsWith(".heic")) return "image/heic";
    if (rel.endsWith(".mp4")) return "video/mp4";
    if (rel.endsWith(".mov")) return "video/quicktime";
    if (rel.endsWith(".m4a")) return "audio/mp4";
    if (rel.endsWith(".mp3")) return "audio/mpeg";
    if (rel.endsWith(".wav")) return "audio/wav";
    return "application/octet-stream";
  }
}
