package com.traveljournal.upload.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Base64;
import javax.imageio.ImageIO;
import java.util.*;

public class UploadService extends Base {

  private static final long PART_SIZE = 5L * 1024 * 1024;

  public UploadService(Data c) {
    super(c);
  }

  private List<String> references(
    String table,
    String t,
    String key,
    String field
  ) {
    return c
      .list(table, t)
      .stream()
      .filter(
        v ->
          v.findValuesAsText("materialId").contains(key) ||
          v
            .path("mediaIds")
            .toString()
            .contains(TextNode.valueOf(key).toString())
      )
      .map(v -> v.path(field).asText())
      .toList();
  }

  private List<ObjectNode> materials() {
    var all = rows("material");
    all.removeIf(
      m ->
        "attachment".equals(m.path("purpose").asText()) ||
        !m.path("pairedWith").asText("").isEmpty()
    );
    all.removeIf(
      m -> p("type") != null && !p("type").equals(m.path("type").asText())
    );
    for (var m : all)
      m.put(
        "usedInJournal",
        !references(
          "journal",
          trip,
          m.path("materialId").asText(),
          "journalId"
        ).isEmpty()
      );
    return all;
  }

  public Object materialGroups() {
    var all = materials();
    var groups = new TreeMap<String, ObjectNode>();
    int pending = 0,
      used = 0,
      generated = 0;
    for (var m : all) {
      var g = groups.computeIfAbsent(m.path("poiId").asText("\uffff"), key ->
        obj(
          "poiId",
          m.get("poiId"),
          "poiName",
          m.path("poiName").asText("未归类")
        )
      );
      g.put("count", g.path("count").asInt() + 1);
      if ("pending".equals(m.path("processing").asText())) pending++;
      if (m.path("usedInJournal").asBoolean()) used++;
      if ("ai".equals(m.path("source").asText())) generated++;
    }
    return obj(
      "total",
      all.size(),
      "groups",
      groups.values(),
      "pendingCount",
      pending,
      "usedCount",
      used,
      "generatedCount",
      generated
    );
  }

  public Object listMaterials() {
    var all = materials();
    if (Boolean.parseBoolean(p("unassigned"))) {
      check(p("poiId") == null, 10001);
      all.removeIf(m -> m.hasNonNull("poiId"));
    }
    all.sort(
      Comparator.<ObjectNode>comparingLong(m -> m.path("createdAt").asLong())
        .thenComparing(m -> m.path("materialId").asText())
        .reversed()
    );
    return page(all);
  }

  public Object tagMaterial() {
    var m = c.get("material", p("id"));
    String t = m.path("tripId").asText();
    m.put("version", version(m, 53008));
    if (b.hasNonNull("poiId")) {
      var poi = c.get("poi", s("poiId"));
      check(t.equals(poi.path("tripId").asText()), 51001);
      m.set("poiName", poi.get("poiName"));
    } else m.putNull("poiName");
    m.setAll(select(b, "tags poiId"));
    return c.put("material", p("id"), t, m.put("updatedAt", now()));
  }

  public Object getUses() {
    String k = p("id");
    var m = c.get("material", k);
    String t = m.path("tripId").asText();
    return obj(
      "version",
      m.get("version"),
      "journalIds",
      references("journal", t, k, "journalId"),
      "recordIds",
      references("record", t, k, "recordId"),
      "postIds",
      references("post", t, k, "postId")
    );
  }

  public Object getImageStyles() {
    return obj(
      "list",
      List.of(
        obj(
          "styleId",
          "watercolor",
          "name",
          "淡彩水彩",
          "examplePrompt",
          "湖畔的黄昏，远山与小船",
          "modes",
          List.of("text_to_image", "image_to_image")
        )
      )
    );
  }

  // ------------------------------------------------------------------ B3: uploads
  private static final Map<String, List<String>> TYPES = Map.of(
    "image", List.of("jpg", "jpeg", "png", "webp", "heic"),
    "video", List.of("mp4", "mov"),
    "audio", List.of("m4a", "mp3", "wav"),
    "live_photo", List.of("jpg", "jpeg", "png", "webp", "heic", "mp4", "mov")
  );

  private static final Map<String, String> MIME = Map.ofEntries(
    Map.entry("jpg", "image/jpeg"),
    Map.entry("jpeg", "image/jpeg"),
    Map.entry("png", "image/png"),
    Map.entry("webp", "image/webp"),
    Map.entry("heic", "image/heic"),
    Map.entry("mp4", "video/mp4"),
    Map.entry("mov", "video/quicktime"),
    Map.entry("m4a", "audio/mp4"),
    Map.entry("mp3", "audio/mpeg"),
    Map.entry("wav", "audio/wav")
  );

  private static boolean mimeMatches(String ext, String mime) {
    String want = MIME.get(ext);
    if (want == null || mime == null) return false;
    String m = mime.toLowerCase(Locale.ROOT).trim();
    if (m.equals(want)) return true;
    if (ext.equals("m4a") && m.equals("audio/x-m4a")) return true;
    if (ext.equals("wav") && m.equals("audio/x-wav")) return true;
    if (ext.equals("mp3") && m.equals("audio/mp3")) return true;
    if ((ext.equals("jpg") || ext.equals("jpeg")) && m.equals("image/jpg")) return true;
    return false;
  }

  private static long maxSize(String type) {
    return switch (type) {
      case "video" -> 500L * 1024 * 1024;
      case "audio" -> 100L * 1024 * 1024;
      default -> 20L * 1024 * 1024;
    };
  }

  private static List<ObjectNode> receipts(JsonNode completed) {
    var out = new ArrayList<ObjectNode>();
    if (completed != null && completed.isObject()) {
      var names = new TreeSet<Integer>();
      completed.fieldNames().forEachRemaining(n -> names.add(Integer.parseInt(n)));
      for (int n : names) out.add(obj("partNumber", n, "etag", completed.get("" + n).asText()));
    }
    return out;
  }

  public Object getUploadTicket() {
    String tripId = b.path("tripId").asText("");
    c.get("trip", tripId);
    String type = s("type"), ext = s("ext"), mime = s("mimeType");
    long size = b.path("size").asLong();
    check(TYPES.containsKey(type) && TYPES.get(type).contains(ext) && mimeMatches(ext, mime), 53001);
    check(size >= 1 && size <= maxSize(type), size > maxSize(type) ? 53002 : 10001);
    String purpose = b.path("purpose").asText("library");
    ObjectNode up;
    if (b.hasNonNull("uploadId")) {
      up = c.get("upload", s("uploadId"));
      check(
        tripId.equals(up.path("tripId").asText()) &&
          type.equals(up.path("type").asText()) &&
          ext.equals(up.path("ext").asText()) &&
          mime.equalsIgnoreCase(up.path("mimeType").asText()) &&
          size == up.path("size").asLong(),
        53003
      );
      check(!"registered".equals(up.path("status").asText()), 53003);
      check(up.path("expireAt").asLong() > now(), 53003);
      up.put("expireAt", now() + 1800).put("updatedAt", now());
      c.put("upload", up.path("uploadId").asText(), tripId, up);
    } else {
      String uid = id();
      int total = (int) ((size + PART_SIZE - 1) / PART_SIZE);
      up = obj(
        "uploadId", uid, "tripId", tripId, "type", type, "ext", ext, "mimeType", mime,
        "size", size, "purpose", purpose, "key", "private/" + tripId + "/" + uid + "." + ext,
        "partSize", PART_SIZE, "totalParts", total,
        "mode", total <= 1 ? "single" : "multipart",
        "status", "uploading", "partEtags", obj(), "uploadToken", id() + id(),
        "createdAt", now(), "expireAt", now() + 1800, "updatedAt", now()
      );
      c.put("upload", uid, tripId, up);
    }
    return ticketView(up);
  }

  private ObjectNode ticketView(ObjectNode up) {
    String uid = up.path("uploadId").asText();
    long expire = up.path("expireAt").asLong();
    int total = up.path("totalParts").asInt();
    long size = up.path("size").asLong(), ps = up.path("partSize").asLong();
    var etags = up.path("partEtags");
    var parts = JSON.createArrayNode();
    for (int n = 1; n <= total; n++) {
      if (etags.has("" + n)) continue;
      long offset = (n - 1) * ps;
      long partLen = Math.min(ps, size - offset);
      String owner = up.has("owner") ? up.path("owner").asText() : c.user;
      parts.add(obj(
        "partNumber", n, "offset", offset, "size", partLen,
        "putUrl", MediaFiles.base() + "/material-uploads/" + uid + "/parts/" + n + "?owner=" + owner + "&token=" + up.path("uploadToken").asText(),
        "headers", obj("Content-Type", up.path("mimeType").asText())
      ));
    }
    return obj(
      "uploadId", uid, "key", up.path("key").asText(), "mode", up.path("mode").asText(),
      "expire", expire, "maxSize", maxSize(up.path("type").asText()),
      "parts", parts, "completed", receipts(etags)
    );
  }

  public Object getUploadState() {
    var up = c.get("upload", p("uploadId"));
    var out = obj("uploadId", up.path("uploadId").asText());
    if ("registered".equals(up.path("status").asText())) {
      out.put("status", "registered").put("materialId", up.path("materialId").asText());
    } else if (up.path("expireAt").asLong() <= now()) {
      out.put("status", "expired").putNull("materialId");
    } else {
      var done = receipts(up.path("partEtags"));
      out.put("status", done.size() >= up.path("totalParts").asInt() ? "uploaded" : "uploading").putNull("materialId");
    }
    out.set("completed", JSON.valueToTree(receipts(up.path("partEtags"))));
    return out;
  }

  public Object confirmUpload() {
    String uid = s("uploadId");
    var up = c.get("upload", uid);
    String tripId = up.path("tripId").asText();
    check(
      tripId.equals(s("tripId")) &&
        up.path("key").asText().equals(s("key")) &&
        up.path("type").asText().equals(s("type")) &&
        up.path("size").asLong() == b.path("size").asLong(),
      53003
    );
    if ("registered".equals(up.path("status").asText())) {
      return toDetail(c.get("material", up.path("materialId").asText()), true);
    }
    check(up.path("expireAt").asLong() > now(), 53003);
    int total = up.path("totalParts").asInt();
    var etags = up.path("partEtags");
    var given = b.path("parts");
    check(given.isArray() && given.size() == total, 53004);
    for (int i = 0; i < total; i++) {
      var part = given.get(i);
      check(part.path("partNumber").asInt() == i + 1, 53004);
      String etag = part.path("etag").asText("");
      check(!etag.isEmpty() && etag.equalsIgnoreCase(etags.path("" + (i + 1)).asText("")), 53004);
    }
    long ps = up.path("partSize").asLong(), size = up.path("size").asLong();
    var merged = new ByteArrayOutputStream();
    try {
      for (int n = 1; n <= total; n++) {
        // 分片是本地暂存文件，只在 Confirm 通过后合并出的私有原件才镜像到 OSS。
        byte[] chunk = Files.readAllBytes(MediaFiles.resolve(partsDir(uid) + "/" + n + ".part"));
        long offset = (n - 1) * ps;
        check(chunk.length == Math.min(ps, size - offset), 53004);
        merged.write(chunk);
      }
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
    byte[] bytes = merged.toByteArray();
    check(bytes.length == size && magicOk(up.path("ext").asText(), bytes), 53005);
    String mid = "m_" + id().substring(0, 16);
    String rel = "private/" + tripId + "/" + mid + "." + up.path("ext").asText();
    MediaFiles.write(rel, bytes);
    var m = obj(
      "materialId", mid, "tripId", tripId, "poiId", null, "poiName", null,
      "tags", JSON.createArrayNode(), "type", up.path("type").asText(),
      "source", "upload", "purpose", up.path("purpose").asText("library"),
      "size", size, "mimeType", up.path("mimeType").asText(),
      "width", null, "height", null, "durationMs", null,
      "thumbnailUrl", null, "thumbnailExpireAt", null, "capturedAt", null,
      "version", 1, "createdAt", now(), "updatedAt", now(),
      "processing", "pending", "usedInJournal", false, "usedInGeneration", false,
      "accessToken", id() + id(), "expireAt", 0L, "filePath", rel,
      "uploadId", uid
    );
    if (b.hasNonNull("poiId")) {
      var poi = c.get("poi", s("poiId"));
      String pt = poi.path("tripId").asText("");
      check(pt.isEmpty() || pt.equals(tripId), 51001);
      m.put("poiId", s("poiId")).put("poiName", poi.path("name").asText(poi.path("poiName").asText("")));
    }
    if (b.has("tags")) m.set("tags", b.get("tags"));
    if (b.hasNonNull("capturedAt")) m.set("capturedAt", b.get("capturedAt"));
    fillMediaInfo(m, bytes, up.path("ext").asText(), up.path("type").asText());
    c.put("material", mid, tripId, m);
    up.put("status", "registered").put("materialId", mid).put("updatedAt", now());
    c.put("upload", uid, tripId, up);
    return toDetail(m, true);
  }

  private static String partsDir(String uploadId) {
    return "parts/" + uploadId;
  }

  private static void fillMediaInfo(ObjectNode m, byte[] bytes, String ext, String type) {
    if (Set.of("image", "live_photo").contains(type) || Set.of("jpg", "jpeg", "png", "webp").contains(ext)) {
      try {
        var img = ImageIO.read(new ByteArrayInputStream(bytes));
        if (img != null) m.put("width", img.getWidth()).put("height", img.getHeight());
        else m.put("width", 1024).put("height", 768);
      } catch (Exception e) {
        m.put("width", 1024).put("height", 768);
      }
    }
    if ("video".equals(type) || "mp4".equals(ext) || "mov".equals(ext)) m.put("durationMs", 5000);
    if ("audio".equals(type)) {
      m.put("durationMs", 3000);
      var wave = JSON.createArrayNode();
      for (int i = 0; i < 32; i++) wave.add((bytes[Math.floorMod(hash(ext + bytes.length).hashCode() + i * 31, bytes.length)] & 0xff) / 255.0);
      m.set("waveform", wave);
    }
  }

  private static boolean magicOk(String ext, byte[] f) {
    return switch (ext) {
      case "png" -> f.length > 8 && (f[0] & 0xff) == 0x89 && f[1] == 'P' && f[2] == 'N' && f[3] == 'G' && f[4] == 0x0d && f[5] == 0x0a;
      case "jpg", "jpeg" -> f.length > 3 && (f[0] & 0xff) == 0xff && (f[1] & 0xff) == 0xd8 && (f[2] & 0xff) == 0xff;
      case "webp" -> f.length > 12 && f[0] == 'R' && f[1] == 'I' && f[2] == 'F' && f[3] == 'F' && f[8] == 'W' && f[9] == 'E' && f[10] == 'B' && f[11] == 'P';
      case "heic" -> f.length > 12 && f[4] == 'f' && f[5] == 't' && f[6] == 'y' && f[7] == 'p';
      case "mp4", "mov", "m4a" -> f.length > 12 && ((f[4] == 'f' && f[5] == 't' && f[6] == 'y' && f[7] == 'p') || (f[4] == 'm' && f[5] == 'o' && f[6] == 'o' && f[7] == 'v'));
      case "mp3" -> f.length > 3 && ((f[0] == 'I' && f[1] == 'D' && f[2] == '3') || ((f[0] & 0xff) == 0xff && (f[1] & 0xe0) == 0xe0));
      case "wav" -> f.length > 12 && f[0] == 'R' && f[1] == 'I' && f[2] == 'F' && f[3] == 'F' && f[8] == 'W' && f[9] == 'A' && f[10] == 'V' && f[11] == 'E';
      default -> false;
    };
  }

  // ------------------------------------------------------------------ material views
  private static final String DETAIL_KEYS =
    "materialId tripId poiId poiName tags type source size mimeType width height durationMs " +
      "thumbnailUrl thumbnailExpireAt capturedAt version createdAt updatedAt url expireAt " +
      "processing usedInJournal usedInGeneration waveform motionMaterialId originTaskId";

  private ObjectNode toDetail(ObjectNode m, boolean refresh) {
    String mid = m.path("materialId").asText();
    long exp = now() + 1800;
    if (refresh) {
      if (!m.hasNonNull("accessToken")) m.put("accessToken", id() + id());
      m.put("expireAt", exp);
      String url = MediaFiles.mediaUrl(mid, c.user, m.path("accessToken").asText(), exp);
      m.put("url", url);
      String type = m.path("type").asText();
      if (Set.of("image", "live_photo", "video").contains(type)) {
        m.put("thumbnailUrl", url + "&variant=thumb").put("thumbnailExpireAt", exp);
      } else {
        m.putNull("thumbnailUrl").putNull("thumbnailExpireAt");
      }
      m.put("updatedAt", now());
      c.put("material", mid, m.path("tripId").asText(), m);
    }
    var out = select(m, DETAIL_KEYS);
    for (String k : List.of("poiId", "poiName", "width", "height", "durationMs", "thumbnailUrl", "thumbnailExpireAt", "capturedAt", "waveform", "motionMaterialId", "originTaskId"))
      if (!out.has(k)) out.putNull(k);
    return out;
  }

  private ObjectNode summary(ObjectNode m) {
    String t = m.path("tripId").asText();
    var copy = m.deepCopy();
    copy.put("usedInJournal", !references("journal", t, m.path("materialId").asText(), "journalId").isEmpty());
    var out = select(copy, DETAIL_KEYS.replace(" url expireAt ", " "));
    for (String k : List.of("poiId", "poiName", "width", "height", "durationMs", "thumbnailUrl", "thumbnailExpireAt", "capturedAt", "waveform", "motionMaterialId", "originTaskId"))
      if (!out.has(k)) out.putNull(k);
    out.remove("waveform");
    return out;
  }

  public Object getMaterial() {
    var m = c.get("material", p("id"));
    return toDetail(m, true);
  }

  public Object pairLive() {
    c.get("trip", trip);
    String stillId = s("stillId"), motionId = s("motionId"), pairKey = s("pairKey");
    var still = c.get("material", stillId);
    var motion = c.get("material", motionId);
    check(still.path("tripId").asText().equals(trip) && motion.path("tripId").asText().equals(trip), 53010);
    if ("live_photo".equals(still.path("type").asText()) && motionId.equals(still.path("motionMaterialId").asText()) && pairKey.equals(still.path("pairKey").asText())) {
      return summary(still);
    }
    check("image".equals(still.path("type").asText()) && "video".equals(motion.path("type").asText()), 53010);
    check("upload".equals(still.path("source").asText()) && "upload".equals(motion.path("source").asText()), 53010);
    check(!still.hasNonNull("motionMaterialId") && motion.path("pairedWith").asText("").isEmpty(), 53010);
    still.put("type", "live_photo").put("motionMaterialId", motionId).put("pairKey", pairKey)
      .put("version", still.path("version").asInt() + 1).put("updatedAt", now());
    motion.put("pairedWith", stillId).put("updatedAt", now());
    c.put("material", stillId, trip, still);
    c.put("material", motionId, trip, motion);
    return summary(still);
  }

  public Object removeMaterial() {
    String id = p("id");
    var m = c.get("material", id);
    String t = m.path("tripId").asText();
    version(m, 53008);
    check("confirmed".equals(p("decision")), 10001);
    for (var j : c.list("journal", t)) {
      for (var block : j.path("blocks")) check(!id.equals(block.path("materialId").asText()), 53009);
    }
    for (var post : c.list("post", null)) {
      if (post.findValuesAsText("materialId").contains(id) || post.path("mediaIds").toString().contains(id)) check(false, 53009);
    }
    for (var msg : c.list("message", t)) {
      var ids = (ArrayNode) msg.path("mediaIds");
      boolean changed = false;
      for (int i = ids.size() - 1; i >= 0; i--) if (id.equals(ids.get(i).asText())) { ids.remove(i); changed = true; }
      if (changed) c.put("message", msg.path("messageId").asText(), t, msg);
    }
    for (var r : c.list("record", t)) {
      var ids = (ArrayNode) r.path("mediaIds");
      boolean changed = false;
      for (int i = ids.size() - 1; i >= 0; i--) if (id.equals(ids.get(i).asText())) { ids.remove(i); changed = true; }
      if (changed) c.put("record", r.path("recordId").asText(), t, r);
    }
    if (m.hasNonNull("filePath")) MediaFiles.delete(m.path("filePath").asText());
    if ("live_photo".equals(m.path("type").asText()) && m.hasNonNull("motionMaterialId")) {
      String mid = m.path("motionMaterialId").asText();
      var pair = c.find("material", mid);
      if (pair != null && id.equals(pair.path("pairedWith").asText())) {
        if (pair.hasNonNull("filePath")) MediaFiles.delete(pair.path("filePath").asText());
        c.remove("material", mid);
      }
    }
    c.remove("material", id);
    return done();
  }

  // ------------------------------------------------------------------ AI image jobs
  public Object generateImage() {
    c.get("trip", trip);
    String mode = s("mode"), prompt = s("prompt").trim(), style = s("styleId");
    check(!prompt.isEmpty() && prompt.length() <= 300, 60005);
    check("watercolor".equals(style), 60001);
    var imageClient = com.traveljournal.ai.ImageClient.get();
    String provider = imageClient == null ? s("provider") : imageClient.normalizeProvider(s("provider"));
    check(imageClient != null && Set.of("seedream", "minimax").contains(provider), 60009);
    check(imageClient.available(provider), 60009);
    if ("text_to_image".equals(mode)) {
      check(!b.has("referenceMaterialId") || b.get("referenceMaterialId").isNull(), 60001);
    } else {
      String ref = s("referenceMaterialId");
      check(!ref.isEmpty(), 60001);
      var rm = c.find("material", ref);
      check(
        rm != null && trip.equals(rm.path("tripId").asText()) && "image".equals(rm.path("type").asText()),
        60008
      );
    }
    if (b.hasNonNull("poiId")) c.get("poi", s("poiId"));
    var input = obj(
      "tripId", trip, "mode", mode, "prompt", prompt, "styleId", style,
      "poiId", b.has("poiId") ? b.get("poiId") : null,
      "provider", provider,
      "referenceMaterialId", b.has("referenceMaterialId") ? b.get("referenceMaterialId") : null
    );
    return taskAck(enqueue("image", trip, input));
  }

  public void processImage(String taskId) {
    var snapshot = c.find("task", taskId);
    if (snapshot == null || !"queued".equals(snapshot.path("status").asText())) return;
    String tId = snapshot.path("tripId").asText();
    var input = (ObjectNode) snapshot.path("input");
    try {
      var imageClient = com.traveljournal.ai.ImageClient.get();
      check(imageClient != null, 60001);
      String provider = imageClient.normalizeProvider(input.path("provider").asText(""));
      check(Set.of("seedream", "minimax").contains(provider), 60009);
      check(imageClient.available(provider), 60009);
      String mode = input.path("mode").asText("text_to_image");
      byte[] refBytes = null;
      String refMime = null;
      if ("image_to_image".equals(mode)) {
        var rm = c.find("material", input.path("referenceMaterialId").asText(""));
        check(rm != null, 60008);
        refBytes = MediaFiles.read(rm.path("filePath").asText(""));
        refMime = rm.path("mimeType").asText("image/png");
      }
      var generated = imageClient.generate(provider, mode, input.path("prompt").asText(""), refBytes, refMime);
      String mid = "m_" + id().substring(0, 16);
      String rel = "private/" + tId + "/" + mid + "." + generated.ext;
      MediaFiles.write(rel, generated.bytes);
      long createdAt = now(), exp = createdAt + 1800;
      String token = id() + id();
      // 生图与文件上传都在锁外完成后，才进短事务落库；若任务期间已被取消，则丢弃结果。
      AccountTx.call(c.user, () -> {
        var t = c.find("task", taskId);
        if (t == null || !"queued".equals(t.path("status").asText())) return null;
        var m = obj(
          "materialId", mid, "tripId", tId, "poiId", null, "poiName", null,
          "tags", JSON.createArrayNode(), "type", "image", "source", "ai",
          "size", generated.bytes.length, "mimeType", generated.mimeType,
          "width", generated.width, "height", generated.height,
          "durationMs", null, "thumbnailUrl", null, "thumbnailExpireAt", null,
          "capturedAt", null, "version", 1, "createdAt", createdAt, "updatedAt", createdAt,
          "processing", "pending", "usedInJournal", false, "usedInGeneration", false,
          "originTaskId", taskId, "accessToken", token, "expireAt", exp, "filePath", rel
        );
        if (input.hasNonNull("poiId")) {
          var poi = c.find("poi", input.path("poiId").asText());
          if (poi != null) {
            m.put("poiId", input.path("poiId").asText()).put("poiName", poi.path("name").asText(""));
          }
        }
        c.put("material", mid, tId, m);
        t.set("result", obj("imageResult", obj(
          "materialId", mid, "url", MediaFiles.mediaUrl(mid, c.user, token, exp),
          "expireAt", exp, "provider", generated.provider, "styleId", input.path("styleId").asText()
        )));
        t.put("status", "succeeded").put("progress", 100).putNull("errorCode").putNull("errorMessage").putNull("retryAfterSec").put("updatedAt", now());
        c.put("task", taskId, tId, t);
        return null;
      });
    } catch (Fault f) {
      String msg = switch (f.code) {
        case 60009 -> "风格或服务不支持当前模式";
        case 60010 -> "输入或结果未通过内容校验";
        case 60008 -> "参考图不可用";
        default -> "图片生成失败";
      };
      failImage(taskId, tId, f.code, msg);
    } catch (Exception e) {
      failImage(taskId, tId, 60001, "图片生成失败");
    }
  }

  private void failImage(String taskId, String tId, int code, String msg) {
    try {
      AccountTx.run(c.user, () -> {
        var t = c.find("task", taskId);
        if (t == null || !"queued".equals(t.path("status").asText())) return;
        t.put("status", "failed").put("progress", 100).put("errorCode", code).put("errorMessage", msg).put("updatedAt", now());
        c.put("task", taskId, tId, t);
      });
    } catch (Exception e) {
      org.slf4j.LoggerFactory.getLogger(UploadService.class).warn("无法记录生图任务失败状态 {}", taskId, e);
    }
  }

  private static byte[] paintWatercolor(String prompt, String seed) throws IOException {
    System.setProperty("java.awt.headless", "true");
    int w = 1024, h = 1024;
    BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = img.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    Random rnd = new Random(hash(prompt + seed).hashCode());
    float hue = rnd.nextFloat() * 0.55f + 0.05f;
    Color skyTop = Color.getHSBColor(hue * 0.35f + 0.5f, 0.28f, 0.97f);
    Color skyBottom = Color.getHSBColor(hue, 0.24f, 1.0f);
    g.setPaint(new GradientPaint(0, 0, skyTop, 0, h * 0.62f, skyBottom));
    g.fillRect(0, 0, w, h);
    // soft sun
    Color sun = Color.getHSBColor(0.09f + rnd.nextFloat() * 0.08f, 0.5f, 1.0f);
    for (int r = 170; r > 20; r -= 12) {
      g.setColor(new Color(sun.getRed(), sun.getGreen(), sun.getBlue(), (int) (8 + (170 - r) * 0.25)));
      g.fill(new Ellipse2D.Double(w * 0.68 - r / 2.0, h * 0.2 - r / 2.0, r, r));
    }
    // watercolor washes
    for (int i = 0; i < 26; i++) {
      Color c = Color.getHSBColor(hue + (rnd.nextFloat() - 0.5f) * 0.18f, 0.25f + rnd.nextFloat() * 0.35f, 0.72f + rnd.nextFloat() * 0.25f);
      g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 16 + rnd.nextInt(22)));
      double rw = 120 + rnd.nextInt(300), rh = 60 + rnd.nextInt(140);
      g.fill(new Ellipse2D.Double(rnd.nextInt(w) - rw / 2, rnd.nextInt((int) (h * 0.55)) - rh / 2, rw, rh));
    }
    // mountain layers
    for (int layer = 0; layer < 4; layer++) {
      Color base = Color.getHSBColor(hue + 0.02f * layer, 0.35f - layer * 0.05f, 0.62f - layer * 0.1f);
      g.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), 150 + layer * 30));
      Path2D p = new Path2D.Double();
      double baseY = h * (0.42 + layer * 0.07);
      p.moveTo(0, h);
      p.lineTo(0, baseY + 60);
      for (int x = 80; x < w; x += 90) {
        p.lineTo(x - 45, baseY + 60 + rnd.nextInt(70) - 35);
        p.lineTo(x, baseY - rnd.nextInt(120) + layer * 20);
      }
      p.lineTo(w, baseY + 60);
      p.lineTo(w, h);
      p.closePath();
      g.fill(p);
    }
    // lake
    g.setColor(new Color(120, 170, 200, 110));
    g.fillRect(0, (int) (h * 0.66), w, h);
    for (int i = 0; i < 28; i++) {
      g.setColor(new Color(255, 255, 255, 22 + rnd.nextInt(32)));
      double y = h * 0.68 + rnd.nextDouble() * h * 0.28, len = 60 + rnd.nextInt(260);
      double x = rnd.nextInt(w);
      g.setStroke(new BasicStroke(2f + rnd.nextInt(3)));
      g.draw(new Line2D.Double(x, y, Math.min(w, x + len), y));
    }
    // leaves / petals
    for (int i = 0; i < 24; i++) {
      g.setColor(new Color(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256), 30));
      double x = rnd.nextInt(w), y = rnd.nextInt(h), r = 5 + rnd.nextInt(18);
      g.fill(new Ellipse2D.Double(x, y, r * 1.8, r));
    }
    // paper border
    g.setColor(new Color(255, 252, 240, 150));
    g.setStroke(new BasicStroke(26));
    g.drawRect(0, 0, w, h);
    // caption in Chinese if a CJK font exists
    try {
      String caption = prompt.length() > 26 ? prompt.substring(0, 26) : prompt;
      Font font = new Font("Microsoft YaHei", Font.PLAIN, 34);
      if (font.canDisplayUpTo(caption) == -1) {
        g.setFont(font);
        g.setColor(new Color(35, 55, 75, 210));
        g.drawString(caption, 70, h - 64);
      }
    } catch (Exception ignored) {}
    g.dispose();
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(img, "png", out);
    return out.toByteArray();
  }
}
