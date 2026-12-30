package com.traveljournal.user.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.AccountTx;
import com.traveljournal.common.Base;
import com.traveljournal.common.Data;
import com.traveljournal.common.MediaFiles;
import com.traveljournal.user.entity.AccountEntity;
import com.traveljournal.user.mapper.AccountMapper;
import com.traveljournal.user.mapper.ChallengeMapper;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** B1 account lifecycle: sensitive confirmation, immediate revocation, export, and deferred purge. */
public class AccountService extends Base {

  private static final Logger log = LoggerFactory.getLogger(AccountService.class);
  private static final String DELETE_PURPOSE = "delete_account";

  /** Tables included in the personal export (owner-scoped documents only). */
  private static final List<String> EXPORT_TABLES = List.of(
    "profile", "consent", "trip", "budget", "expense", "message", "record", "receipt",
    "journal", "material", "batch", "finding", "draft", "sample", "track", "plan", "poi",
    "command", "nav", "publication", "post", "reaction", "report"
  );

  /** Internal storage paths, bearer-like tokens and signed URLs must never enter an export. */
  private static final Set<String> STRIPPED_KEYS = Set.of(
    "filePath", "accessToken", "uploadToken", "packageToken", "packagePublicToken",
    "publicToken", "publicFiles", "packageFiles", "url", "thumbnailUrl", "mediaUrl",
    "downloadUrl", "putUrl", "partEtags"
  );

  private final AccountMapper accounts;
  private final ChallengeMapper challenges;
  private final SessionService sessions;
  private final ChallengeFailureRecorder failures;

  /** Used by the background export worker. */
  public AccountService(Data c) {
    super(c);
    this.accounts = null;
    this.challenges = null;
    this.sessions = null;
    this.failures = null;
  }

  public AccountService(
    Data c,
    AccountMapper accounts,
    ChallengeMapper challenges,
    SessionService sessions,
    ChallengeFailureRecorder failures
  ) {
    super(c);
    this.accounts = accounts;
    this.challenges = challenges;
    this.sessions = sessions;
    this.failures = failures;
  }

  /** 14.10 Confirms a delete-purpose challenge, revokes access now, and queues physical purging. */
  public ObjectNode erase() {
    check(accounts != null && challenges != null && sessions != null && failures != null, 10500);
    String challengeId = s("challengeId");
    String code = s("code");
    long ts = now();
    var challenge = challenges.selectById(challengeId);
    AccountEntity account = accounts.findById(c.user);
    boolean valid =
      challenge != null &&
      account != null &&
      DELETE_PURPOSE.equals(challenge.purpose) &&
      challenge.consumedAt == null &&
      challenge.expires != null &&
      challenge.expires > ts &&
      challenge.attempts != null &&
      challenge.attempts < LoginService.MAX_ATTEMPTS &&
      account.phone.equals(challenge.phone) &&
      c.device != null &&
      c.device.equals(challenge.device);
    check(valid, 40004);

    String expected = hash(challengeId + ":" + code);
    boolean matches = MessageDigest.isEqual(
      expected.getBytes(StandardCharsets.UTF_8),
      challenge.codeHash.getBytes(StandardCharsets.UTF_8)
    );
    if (!matches) {
      failures.record(challengeId, ts);
      throw new Fault(40004);
    }
    check(
      challenges.consumeForPurpose(challengeId, DELETE_PURPOSE, ts, LoginService.MAX_ATTEMPTS) == 1,
      40004
    );

    String owner = c.user;
    String phone = account.phone;
    // Immediate revocation happens in the same transaction as acceptance.
    sessions.revokeAccount(owner);
    c.db.posts().revokePublicByOwner(owner, ts);
    c.db.publications().revokeByOwner(owner, ts);
    // Jobs accepted before erasure must not produce new files or results after revocation.
    for (var task : c.list("task", null)) {
      String status = task.path("status").asText();
      if ("queued".equals(status) || "running".equals(status)) {
        task.put("status", "cancelled").putNull("result").putNull("retryAfterSec")
          .put("errorCode", 60003).put("errorMessage", "账号已注销").put("updatedAt", ts);
        c.put("task", task.path("taskId").asText(), "", task);
      }
    }
    accounts.deleteById(owner);
    challenges.deleteByPhone(phone);

    String jobId = "del_" + id();
    var job = obj(
      "deletionId", jobId,
      "accountId", owner,
      "phone", phone,
      "status", "queued",
      "createdAt", ts,
      "updatedAt", ts
    );
    c.put("accountDeletion", jobId, "", job);
    return done();
  }

  /** 14.11 Accepts a confirmed personal-data export. tripId stays JSON null on the task. */
  public ObjectNode personalDownload() {
    check("confirmed".equals(s("decision")), 10001);
    String taskId = id();
    long ts = now();
    var task = obj(
      "taskId", taskId,
      "tripId", null,
      "taskType", "account_export",
      "status", "queued",
      "progress", 0,
      "errorCode", null,
      "errorMessage", null,
      "retryAfterSec", 2,
      "result", null,
      "input", obj("decision", "confirmed"),
      "createdAt", ts,
      "updatedAt", ts
    );
    c.put("task", taskId, "", task);
    return taskAck(task);
  }

  /** Worker entry for taskType=account_export: writes one downloadable ZIP and exposes it via 7.1. */
  public void processExport(String taskId) {
    var snapshot = c.find("task", taskId);
    if (snapshot == null || !"queued".equals(snapshot.path("status").asText())) return;
    var t = snapshot.deepCopy();
    try {
      long ts = now();
      var data = JSON.createObjectNode();
      int trips = 0, journals = 0, records = 0, materials = 0;
      for (String table : EXPORT_TABLES) {
        var rows = c.list(table, null);
        var arr = JSON.createArrayNode();
        for (var row : rows) arr.add(sanitize(row));
        data.set(table, arr);
        switch (table) {
          case "trip" -> trips = rows.size();
          case "journal" -> journals = rows.size();
          case "record" -> records = rows.size();
          case "material" -> materials = rows.size();
          default -> {}
        }
      }

      var manifestItems = JSON.createArrayNode();
      for (var m : c.list("material", null)) {
        manifestItems.add(obj(
          "materialId", m.path("materialId").asText(),
          "tripId", m.path("tripId").asText(),
          "type", m.path("type").asText(),
          "source", m.path("source").asText(),
          "purpose", m.path("purpose").asText("library"),
          "mimeType", m.path("mimeType").asText(),
          "size", m.path("size").asLong(0),
          "tags", m.path("tags").deepCopy(),
          "poiId", m.hasNonNull("poiId") ? m.path("poiId").asText() : null,
          "poiName", m.hasNonNull("poiName") ? m.path("poiName").asText() : null,
          "capturedAt", m.hasNonNull("capturedAt") ? m.path("capturedAt").asLong() : null,
          "createdAt", m.path("createdAt").asLong(0),
          "authorized", true
        ));
      }
      var manifest = obj(
        "schemaVersion", 1,
        "generatedAt", ts,
        "accountId", c.user,
        "authorizationBasis", "本人账号数据导出",
        "items", manifestItems
      );
      var counts = obj(
        "trips", trips,
        "journals", journals,
        "records", records,
        "authorizedMedia", materials
      );
      var root = obj(
        "schemaVersion", 1,
        "exportedAt", ts,
        "accountId", c.user,
        "counts", counts,
        "data", data
      );
      String readme =
        "AI旅行手帐 · 个人数据导出\n\n" +
        "本压缩包由账号本人确认后生成，仅包含该账号归属的数据。\n" +
        "account-export.json：个人资料、协议同意记录、旅行、记录、手帐、账本、整理结果等结构化数据。\n" +
        "media-manifest.json：授权媒体清单（仅元数据，不含其他账号内容）。\n" +
        "下载地址限时有效；请妥善保管压缩包。\n";

      byte[] zip = zip(
        "account-export.json", pretty(root).getBytes(StandardCharsets.UTF_8),
        "media-manifest.json", pretty(manifest).getBytes(StandardCharsets.UTF_8),
        "README.txt", readme.getBytes(StandardCharsets.UTF_8)
      );
      String rel = "exports/" + taskId + "/0.bin";
      MediaFiles.write(rel, zip);
      long exp = ts + 3600;
      String token = id() + id();
      String name = "个人数据导出-" + c.user.substring(0, Math.min(c.user.length(), 12)) + ".zip";
      var stored = obj("name", name, "mimeType", "application/zip", "size", (long) zip.length, "path", rel);
      t.set("packageFiles", JSON.createArrayNode().add(stored));
      t.put("packageToken", token).put("packageExpireAt", exp);
      String url = MediaFiles.base() + "/media/exports/" + taskId + "/0?owner=" + c.user +
        "&token=" + token + "&expires=" + exp;
      var file = obj(
        "name", name,
        "mimeType", "application/zip",
        "size", (long) zip.length,
        "url", url,
        "expireAt", exp
      );
      String summary = "已导出个人资料、" + trips + " 次旅行、" + journals + " 本手帐、" +
        records + " 条记录及 " + materials + " 个授权媒体条目。";
      t.set(
        "result",
        obj("account_exportResult", obj(
          "format", "account",
          "summary", summary,
          "files", JSON.createArrayNode().add(file)
        ))
      );
      t.put("status", "succeeded").put("progress", 100)
        .putNull("errorCode").putNull("errorMessage").putNull("retryAfterSec")
        .put("updatedAt", now());
    } catch (Exception e) {
      log.warn("account export task failed", e);
      t.put("status", "failed").put("progress", 0)
        .put("errorCode", 70004).put("errorMessage", "个人数据导出失败")
        .putNull("retryAfterSec").putNull("result")
        .put("updatedAt", now());
    }
    // 读库、打包与 OSS 上传都在锁外完成；仅最后落库时进短事务并重查任务状态。
    boolean ok = "succeeded".equals(t.path("status").asText());
    AccountTx.run(c.user, () -> {
      var cur = c.find("task", taskId);
      if (cur == null || !"queued".equals(cur.path("status").asText())) return; // 已取消：丢弃结果
      if (ok) {
        cur.set("packageFiles", t.path("packageFiles").deepCopy());
        cur.put("packageToken", t.path("packageToken").asText());
        cur.put("packageExpireAt", t.path("packageExpireAt").asLong());
        cur.set("result", t.path("result").deepCopy());
        cur.put("status", "succeeded").put("progress", 100)
          .putNull("errorCode").putNull("errorMessage");
      } else {
        cur.put("status", "failed").put("progress", 0)
          .put("errorCode", t.path("errorCode").asInt(70004))
          .put("errorMessage", t.path("errorMessage").asText("个人数据导出失败"))
          .putNull("result");
      }
      cur.putNull("retryAfterSec").put("updatedAt", t.path("updatedAt").asLong(now()));
      c.put("task", taskId, "", cur);
    });
  }

  private static byte[] zip(String n1, byte[] b1, String n2, byte[] b2, String n3, byte[] b3) {
    try {
      var out = new ByteArrayOutputStream();
      try (var z = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
        z.putNextEntry(new ZipEntry(n1));
        z.write(b1);
        z.closeEntry();
        z.putNextEntry(new ZipEntry(n2));
        z.write(b2);
        z.closeEntry();
        z.putNextEntry(new ZipEntry(n3));
        z.write(b3);
        z.closeEntry();
      }
      return out.toByteArray();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static String pretty(JsonNode node) {
    try {
      return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(node);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static JsonNode sanitize(JsonNode node) {
    if (node.isObject()) {
      var out = JSON.createObjectNode();
      Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
      while (fields.hasNext()) {
        var e = fields.next();
        if (STRIPPED_KEYS.contains(e.getKey())) continue;
        out.set(e.getKey(), sanitize(e.getValue()));
      }
      return out;
    }
    if (node.isArray()) {
      var out = JSON.createArrayNode();
      for (var v : node) out.add(sanitize(v));
      return out;
    }
    return node.deepCopy();
  }
}
