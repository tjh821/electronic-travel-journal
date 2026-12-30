package com.traveljournal.organization.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.ai.TravelAi;
import com.traveljournal.common.*;
import com.traveljournal.map.service.Geo;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;

public class OrganizationService extends Base {

  public OrganizationService(Data c) {
    super(c);
  }

  private List<ObjectNode> items(String k) {
    var all = c.list("finding", null);
    all.removeIf(v -> !k.equals(v.path("batchId").asText()));
    all.forEach(v -> v.remove(List.of("batchId", "tripId")));
    return all;
  }

  public Object findings() {
    c.get("batch", p("batchId"));
    return page(items(p("batchId")));
  }

  public Object correctItem() {
    var v = c.get("finding", p("itemId"));
    String t = v.path("tripId").asText(),
      key = v.path("batchId").asText();
    var batch = c.get("batch", key);
    if (b.hasNonNull("poiId")) check(
      t.equals(c.get("poi", s("poiId")).path("tripId").asText()),
      51001
    );
    v.put("version", version(v, 61003));
    v.setAll(select(b, "category text poiId"));
    c.put("finding", p("itemId"), t, v);
    c.put(
      "batch",
      key,
      t,
      batch.put("version", batch.path("version").asInt() + 1)
    );
    invalidate(t);
    v.remove(List.of("batchId", "tripId"));
    return v;
  }

  public Object getBatch() {
    String k = p("batchId");
    var v = c.get("batch", k);
    var all = items(k);
    var groups = v.putArray("groups");
    for (String cat : "places observations audio visual expenses".split(" "))
      groups.add(
        obj(
          "category",
          cat,
          "count",
          all
            .stream()
            .filter(x -> cat.equals(x.path("category").asText()))
            .count()
        )
      );
    v.remove("tripId");
    return v;
  }

  public Object previewDraft() {
    var t = c.get("trip", trip);
    verifyTemplate();
    var source = owned("batch", s("batchId"));
    version(source, 61003);
    var ids = new LinkedHashSet<String>();
    ids.add(s("batchId"));
    b.path("otherBatchIds").forEach(x -> ids.add(x.asText()));
    var blocks = JSON.createArrayNode();
    var versions = obj();
    for (String key : ids) {
      versions.set(key, owned("batch", key).get("version"));
      for (var v : items(key)) {
        if ("expenses".equals(v.path("category").asText())) continue;
        if (!v.path("text").asText().isBlank()) blocks.add(
          obj(
            "blockId",
            id(),
            "type",
            "observation",
            "sourceId",
            v.get("itemId"),
            "runs",
            List.of(obj("text", v.get("text")))
          )
        );
        for (var m : v.path("mediaIds"))
          blocks.add(
            obj(
              "blockId",
              id(),
              "type",
              owned("material", m.asText()).get("type"),
              "materialId",
              m
            )
          );
      }
    }
    if (b.path("includeExpenses").asBoolean()) for (var e : rows("expense")) {
      versions.set(e.path("expenseId").asText(), e.get("version"));
      blocks.add(
        obj(
          "blockId",
          id(),
          "type",
          "expense",
          "sourceId",
          e.get("expenseId"),
          "runs",
          List.of(
            obj(
              "text",
              e.path("note").asText() +
                " " +
                e.path("currency").asText() +
                " " +
                java.math.BigDecimal.valueOf(e.path("amountMinor").asLong(), 2)
            )
          )
        )
      );
    }
    check(!blocks.isEmpty(), 61004);
    var content = select(b, "templateId templateVersion");
    content
      .put("tripId", trip)
      .put(
        "title",
        t
          .path("destination")
          .asText()
          .substring(0, Math.min(56, t.path("destination").asText().length())) +
          "旅行记"
      )
      .set("blocks", blocks);
    String k = id();
    var draft = obj(
      "draftId",
      k,
      "content",
      content,
      "expireAt",
      now() + 900,
      "sourceBatchIds",
      ids
    );
    var snapshot = draft.deepCopy();
    snapshot.set("versions", versions);
    c.put("draft", k, trip, snapshot);
    return draft;
  }

  public Object sharePreview() {
    var j = c.get("journal", s("journalId"));
    version(j, 70002);
    int images = 0,
      videos = 0,
      audios = 0;
    var text = new StringBuilder();
    for (var block : j.get("blocks")) {
      switch (block.path("type").asText()) {
        case "image", "route", "live_photo" -> images++;
        case "video" -> videos++;
        case "audio" -> audios++;
        default -> {
          for (var run : block.path("runs"))
            text.append(run.path("text").asText());
          text.append(" ");
        }
      }
    }
    return obj(
      "title",
      j.get("title"),
      "summary",
      text.toString().trim(),
      "imageCount",
      images,
      "videoCount",
      videos,
      "audioCount",
      audios,
      "warning",
      "静态图片和 PDF 不播放音视频。"
    );
  }

  // ---------------------------------------------------------------------
  // B4: 明确指令整理 / 生成手帐草稿
  // ---------------------------------------------------------------------
  private static final Pattern ORGANIZE_CMD = Pattern.compile(
    "^(请|麻烦)?(你)?(帮我|给我|帮忙)?(把|将)?((今天|今日|昨天|本次|这次|这些|那些|我的|所有的|所有|全部|旅行|行程|的|记录|照片|笔记|内容|我)*)?(整理|归档|归纳|汇总)(一下|下)?((今天|今日|昨天|本次|这次|这些|那些|我的|所有的|所有|全部|旅行|行程|的|记录|照片|笔记|内容|我|吧|呗|。|！|!)*)$"
  );
  private static final Pattern SPEND_LEAD = Pattern.compile(
    "(花了|花费|消费|付了|支付|买了|购买|门票|打车|车费|餐费|房费|住宿费|用了|结账|付账)"
  );
  private static final Pattern SPEND_NUM = Pattern.compile(
    "\\d+(\\.\\d+)?\\s*(元|块|￥|¥|RMB|CNY|USD|美元)"
  );
  private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

  public static boolean isOrganizeCommand(String text) {
    if (text == null) return false;
    String t = text.trim();
    if (t.isEmpty() || t.length() > 120) return false;
    for (String no : List.of("不用整理", "不要整理", "别整理", "先不整理", "不整理")) {
      if (t.contains(no)) return false;
    }
    return ORGANIZE_CMD.matcher(t).find();
  }

  private static final List<String> CATEGORIES = List.of(
    "places",
    "observations",
    "audio",
    "visual",
    "expenses"
  );

  private ObjectNode finding(
    String batchId,
    String tripId,
    String recordId,
    String category,
    String text,
    List<String> mediaIds,
    String poiId,
    String expenseId,
    ObjectNode pending
  ) {
    String body = text == null ? "" : text.trim();
    if (body.isEmpty()) body = "记录";
    if (body.length() > 4000) body = body.substring(0, 4000);
    ObjectNode f = obj(
      "itemId",
      "f_" + id(),
      "batchId",
      batchId,
      "tripId",
      tripId,
      "recordId",
      recordId,
      "category",
      category,
      "text",
      body,
      "mediaIds",
      mediaIds == null ? List.of() : mediaIds,
      "version",
      1
    );
    if (poiId != null) f.put("poiId", poiId);
    if (expenseId != null) f.put("expenseId", expenseId);
    if (pending != null) f.set("pending", pending);
    return f;
  }

  public ObjectNode createOrganize(
    String commandMessageId,
    String scope,
    List<String> recordIds,
    String date,
    String retryBatchId
  ) {
    String t = trip;
    ObjectNode tripRow = c.get("trip", t);
    check(commandMessageId != null && !commandMessageId.isBlank(), 61001);
    ObjectNode commandMessage = null;
    for (var m : c.list("message", t)) {
      if (commandMessageId.equals(m.path("messageId").asText())) {
        commandMessage = m;
        break;
      }
    }
    check(
      commandMessage != null &&
        "user".equals(commandMessage.path("role").asText()) &&
        isOrganizeCommand(commandMessage.path("text").asText()),
      61001
    );
    for (var tk : c.list("task", t)) {
      if (
        "organize".equals(tk.path("taskType").asText()) &&
        commandMessageId.equals(tk.path("input").path("commandMessageId").asText())
      ) {
        return tk;
      }
    }
    check(
      List.of("trip", "date", "records").contains(scope),
      61001
    );
    List<ObjectNode> records = c.list("record", t);
    Map<String, ObjectNode> byId = new LinkedHashMap<>();
    for (var r : records) byId.put(r.path("recordId").asText(), r);
    List<ObjectNode> selected = new ArrayList<>();
    if ("trip".equals(scope)) {
      selected.addAll(records);
    } else if ("date".equals(scope)) {
      check(date != null && date.matches("\\d{4}-\\d{2}-\\d{2}"), 61001);
      LocalDate day;
      try {
        day = LocalDate.parse(date);
      } catch (Exception e) {
        throw new Fault(61001);
      }
      for (var r : records) {
        long at = r.path("recordedAt").asLong(0);
        if (at > 0 && Instant.ofEpochSecond(at).atZone(ZONE).toLocalDate().equals(day)) {
          selected.add(r);
        }
      }
    } else {
      check(recordIds != null && !recordIds.isEmpty(), 61001);
      Set<String> wanted = new LinkedHashSet<>(recordIds);
      for (String rid : wanted) {
        ObjectNode r = byId.get(rid);
        check(r != null && t.equals(r.path("tripId").asText()), 61004);
        selected.add(r);
      }
    }
    if (retryBatchId != null && !retryBatchId.isBlank()) {
      ObjectNode batch = c.find("batch", retryBatchId);
      check(batch != null && t.equals(batch.path("tripId").asText()), 61004);
      Set<String> failed = new HashSet<>();
      for (var x : batch.path("failedRecordIds")) failed.add(x.asText());
      for (var f : batch.path("failures")) failed.add(f.path("recordId").asText());
      selected.removeIf(r -> !failed.contains(r.path("recordId").asText()));
    }
    check(!selected.isEmpty(), 61004);
    List<String> ids = new ArrayList<>();
    for (var r : selected) ids.add(r.path("recordId").asText());
    ObjectNode input = obj(
      "commandMessageId",
      commandMessageId,
      "scope",
      scope,
      "recordIds",
      ids
    );
    if (date != null) input.put("date", date);
    if (retryBatchId != null && !retryBatchId.isBlank()) input.put(
      "retryBatchId",
      retryBatchId
    );
    input.put("total", ids.size());
    // keep trip version snapshot for command binding (unused by worker)
    input.put("tripVersion", tripRow.path("version").asInt(0));
    ObjectNode task = enqueue("organize", t, input);
    task.put("processed", 0).put("total", ids.size()).put("etaSec", 2);
    c.put("task", task.get("taskId").asText(), t, task);
    return task;
  }

  public Object organize() {
    c.get("trip", trip);
    String scope = s("scope");
    List<String> recordIds = new ArrayList<>();
    for (var x : b.path("recordIds")) recordIds.add(x.asText());
    String date = b.hasNonNull("date") ? s("date") : null;
    String retry = b.hasNonNull("retryBatchId") ? s("retryBatchId") : null;
    return taskAck(createOrganize(s("commandMessageId"), scope, recordIds, date, retry));
  }

  private void failTask(String taskId, String t, int code, String message) {
    ObjectNode task = c.find("task", taskId);
    if (task == null) return;
    task.put("status", "failed");
    task.put("errorCode", code);
    task.put("errorMessage", message);
    task.put("retryAfterSec", 2);
    task.putNull("result");
    task.put("updatedAt", now());
    c.put("task", taskId, t, task);
  }

  public void processOrganize(String taskId) {
    ObjectNode task = c.find("task", taskId);
    if (task == null || !"queued".equals(task.path("status").asText())) return;
    String t = task.path("tripId").asText();
    c.params.put("tripId", t);
    ObjectNode input = task.path("input").isObject()
      ? (ObjectNode) task.get("input")
      : JSON.createObjectNode();
    task.put("status", "running").put("progress", 5).put("updatedAt", now());
    c.put("task", taskId, t, task);
    List<String> inputIds = new ArrayList<>();
    for (var x : input.path("recordIds")) inputIds.add(x.asText());
    int total = inputIds.size();
    String batchId = "b_" + id();
    List<ObjectNode> findings = new ArrayList<>();
    ArrayNode failures = JSON.createArrayNode();
    ArrayNode failedIds = JSON.createArrayNode();
    Set<String> okIds = new LinkedHashSet<>();
    try {
      ObjectNode tripRow = c.find("trip", t);
      for (String rid : inputIds) {
        ObjectNode rec = c.find("record", rid);
        if (rec == null || !t.equals(rec.path("tripId").asText())) {
          failures.add(
            obj("recordId", rid, "errorCode", 61004, "reason", "记录不存在或不属于当前旅行")
          );
          failedIds.add(rid);
          continue;
        }
        String rtext = rec.path("text").asText("").trim();
        List<String> mids = new ArrayList<>();
        for (var m : rec.path("mediaIds")) mids.add(m.asText());
        if (rtext.isEmpty() && mids.isEmpty()) {
          failures.add(obj("recordId", rid, "errorCode", 61004, "reason", "记录内容为空，无法识别"));
          failedIds.add(rid);
          continue;
        }
        okIds.add(rid);
        // 1) observations
        if (!rtext.isEmpty()) findings.add(
          finding(batchId, t, rid, "observations", rtext, List.of(), null, null, null)
        );
        // 2) places
        ObjectNode hit = null;
        for (var poi : Geo.allBuiltin()) {
          String name = poi.path("name").asText();
          if (!name.isEmpty() && rtext.contains(name)) {
            hit = poi;
            break;
          }
        }
        if (hit != null) {
          findings.add(
            finding(
              batchId,
              t,
              rid,
              "places",
              rtext.isEmpty() ? hit.path("name").asText() : rtext,
              List.of(),
              hit.path("poiId").asText(),
              null,
              null
            )
          );
        } else if (rec.hasNonNull("location")) {
          findings.add(
            finding(
              batchId,
              t,
              rid,
              "places",
              rtext.isEmpty() ? "到访地点" : rtext,
              List.of(),
              null,
              null,
              null
            )
          );
        }
        // 3) media → audio / visual
        List<String> audioIds = new ArrayList<>();
        List<String> visualIds = new ArrayList<>();
        for (String mid : mids) {
          ObjectNode m = c.find("material", mid);
          if (m == null) continue;
          String type = m.path("type").asText();
          if ("audio".equals(type)) audioIds.add(mid);
          else if (
            "image".equals(type) ||
            "video".equals(type) ||
            "live_photo".equals(type)
          ) visualIds.add(mid);
        }
        if (!audioIds.isEmpty()) findings.add(
          finding(
            batchId,
            t,
            rid,
            "audio",
            rtext.isEmpty() ? "语音记录" : rtext,
            audioIds,
            null,
            null,
            null
          )
        );
        if (!visualIds.isEmpty()) findings.add(
          finding(
            batchId,
            t,
            rid,
            "visual",
            rtext.isEmpty() ? "旅行影像记录" : rtext,
            visualIds,
            null,
            null,
            null
          )
        );
        // 4) expenses: confirmed only carries expenseId, unconfirmed → pending finding, never writes ledger
        String eid = rec.hasNonNull("expenseId") ? rec.path("expenseId").asText() : "";
        if (!eid.isEmpty()) {
          findings.add(
            finding(
              batchId,
              t,
              rid,
              "expenses",
              rtext.isEmpty() ? "已确认消费" : rtext,
              List.of(),
              null,
              eid,
              null
            )
          );
        } else if (
          !rtext.isEmpty() &&
          (SPEND_LEAD.matcher(rtext).find() || SPEND_NUM.matcher(rtext).find())
        ) {
          String cmdId = "cmd_" + id();
          long expire = now() + 900;
          ObjectNode pending = obj(
            "commandId",
            cmdId,
            "summary",
            rtext,
            "missingFields",
            List.of("amountMinor", "occurredAt", "splitMode"),
            "expireAt",
            expire
          );
          ObjectNode cmd = obj(
            "commandId",
            cmdId,
            "tripId",
            t,
            "intent",
            "expense",
            "payload",
            obj("note", rtext),
            "missingFields",
            List.of("amountMinor", "occurredAt", "splitMode"),
            "summary",
            rtext,
            "status",
            "pending",
            "expireAt",
            expire,
            "version",
            tripRow == null ? 0 : tripRow.path("version").asInt(0),
            "recordId",
            rid,
            "createdAt",
            now(),
            "updatedAt",
            now()
          );
          c.put("command", cmdId, t, cmd);
          findings.add(
            finding(batchId, t, rid, "expenses", rtext, List.of(), null, null, pending)
          );
        }
      }
      for (var f : findings) c.put("finding", f.path("itemId").asText(), t, f);
      String status = failures.isEmpty() ? "complete" : "partial";
      ObjectNode batch = obj(
        "batchId",
        batchId,
        "tripId",
        t,
        "commandMessageId",
        input.path("commandMessageId").asText(""),
        "scope",
        input.path("scope").asText("trip"),
        "recordIds",
        inputIds,
        "status",
        status,
        "failures",
        failures,
        "failedRecordIds",
        failedIds,
        "version",
        1,
        "createdAt",
        now(),
        "updatedAt",
        now()
      );
      if (input.hasNonNull("date")) batch.put("date", input.path("date").asText());
      if (input.hasNonNull("retryBatchId")) batch.put(
        "retryBatchId",
        input.path("retryBatchId").asText()
      );
      c.put("batch", batchId, t, batch);
      for (String rid : okIds) {
        ObjectNode rec = c.find("record", rid);
        if (rec == null) continue;
        if (!"booked".equals(rec.path("status").asText())) rec.put("status", "organized");
        rec.put("updatedAt", now());
        c.put("record", rid, t, rec);
      }
      if (okIds.isEmpty()) {
        task.put("processed", 0).put("total", total).put("etaSec", 2);
        failTask(taskId, t, 61004, "没有可整理的记录");
        return;
      }
      ArrayNode groups = JSON.createArrayNode();
      for (String cat : CATEGORIES) {
        long count = findings.stream().filter(f -> cat.equals(f.path("category").asText())).count();
        groups.add(obj("category", cat, "count", count));
      }
      ObjectNode organized = obj(
        "batchId",
        batchId,
        "status",
        status,
        "groups",
        groups,
        "failures",
        failures.deepCopy(),
        "version",
        1
      );
      task.put("status", "succeeded");
      task.put("progress", 100);
      task.putNull("errorCode");
      task.putNull("errorMessage");
      task.putNull("retryAfterSec");
      task.put("processed", okIds.size());
      task.put("total", total);
      task.put("etaSec", 0);
      task.set("result", obj("organizeResult", organized));
      task.put("updatedAt", now());
      c.put("task", taskId, t, task);
    } catch (Fault f) {
      failTask(taskId, t, f.code, "整理失败");
    } catch (Exception e) {
      failTask(taskId, t, 61004, "整理失败：" + e.getMessage());
    }
  }

  private void checkDraftSources(ObjectNode draft) {
    Set<String> batchIds = new HashSet<>();
    for (var x : draft.path("sourceBatchIds")) batchIds.add(x.asText());
    ObjectNode versions = draft.path("versions").isObject()
      ? (ObjectNode) draft.get("versions")
      : JSON.createObjectNode();
    check(!batchIds.isEmpty(), 61003);
    for (String id : batchIds) {
      ObjectNode b = c.find("batch", id);
      check(
        b != null && Objects.equals(versions.path(id).asInt(-1), b.path("version").asInt(-2)),
        61003
      );
      check(versions.has(id), 61003);
    }
    var it = versions.fields();
    while (it.hasNext()) {
      var e = it.next();
      String k = e.getKey();
      if (batchIds.contains(k)) continue;
      ObjectNode exp = c.find("expense", k);
      check(
        exp != null && e.getValue().asInt(-1) == exp.path("version").asInt(-2),
        61003
      );
    }
  }

  public Object generateDraft() {
    c.get("trip", trip);
    check("confirmed".equals(s("decision")), 10001);
    // Drafts are invalidated (deleted) as soon as any source changes; treat a missing
    // draft as a stale source version rather than a generic 404 so the client knows
    // it must refresh the preview (18.2 documents 61003 for this case).
    ObjectNode draft = c.find("draft", s("draftId"));
    check(draft != null, 61003);
    check(trip.equals(draft.path("content").path("tripId").asText()), 71004);
    check(draft.path("expireAt").asLong(0) > now(), 71004);
    ObjectNode content = draft.path("content").isObject()
      ? (ObjectNode) draft.get("content")
      : JSON.createObjectNode();
    check(
      "tpl_clean".equals(content.path("templateId").asText()) &&
        content.path("templateVersion").asInt() == 1,
      70005
    );
    checkDraftSources(draft);
    String draftId = s("draftId");
    for (var tk : c.list("task", trip)) {
      if (
        "journal".equals(tk.path("taskType").asText()) &&
        draftId.equals(tk.path("input").path("draftId").asText())
      ) return taskAck(tk);
    }
    ObjectNode input = obj("draftId", draftId);
    ObjectNode task = enqueue("journal", trip, input);
    task.put("processed", 0).put("total", 1).put("etaSec", 1);
    c.put("task", task.get("taskId").asText(), trip, task);
    return taskAck(task);
  }

  public void processJournal(String taskId) {
    ObjectNode task = c.find("task", taskId);
    if (task == null || !"queued".equals(task.path("status").asText())) return;
    String t = task.path("tripId").asText();
    c.params.put("tripId", t);
    task.put("status", "running").put("progress", 5).put("updatedAt", now());
    c.put("task", taskId, t, task);
    try {
      c.get("trip", t);
      String draftId = task.path("input").path("draftId").asText();
      ObjectNode draft = c.find("draft", draftId);
      check(draft != null, 61003);
      check(t.equals(draft.path("content").path("tripId").asText()), 71004);
      check(draft.path("expireAt").asLong(0) > now(), 71004);
      ObjectNode content = draft.path("content").isObject()
        ? (ObjectNode) draft.get("content")
        : JSON.createObjectNode();
      check(
        "tpl_clean".equals(content.path("templateId").asText()) &&
          content.path("templateVersion").asInt() == 1,
        70005
      );
      checkDraftSources(draft);
      String newId = id();
      ObjectNode newContent = content.deepCopy();
      newContent.put("draftId", newId);
      newContent.put("tripId", t);
      // Optional DeepSeek polish: only rewrites title/observation text in place; any AI
      // failure leaves the deterministic rule-built draft untouched.
      TravelAi.polishJournal(newContent);
      long expire = now() + 1800;
      ArrayNode sources = draft.path("sourceBatchIds").isArray()
        ? ((ArrayNode) draft.get("sourceBatchIds")).deepCopy()
        : JSON.createArrayNode();
      ObjectNode fresh = obj(
        "draftId",
        newId,
        "content",
        newContent,
        "expireAt",
        expire,
        "sourceBatchIds",
        sources,
        "versions",
        draft.path("versions").isObject()
          ? draft.get("versions").deepCopy()
          : JSON.createObjectNode()
      );
      c.put("draft", newId, t, fresh);
      ObjectNode result = obj(
        "draftId",
        newId,
        "content",
        newContent.deepCopy(),
        "expireAt",
        expire,
        "sourceBatchIds",
        sources.deepCopy()
      );
      task.put("status", "succeeded");
      task.put("progress", 100);
      task.putNull("errorCode");
      task.putNull("errorMessage");
      task.putNull("retryAfterSec");
      task.put("processed", 1);
      task.put("total", 1);
      task.put("etaSec", 0);
      task.set("result", obj("journalResult", result));
      task.put("updatedAt", now());
      c.put("task", taskId, t, task);
    } catch (Fault f) {
      failTask(taskId, t, f.code, "生成手帐草稿失败");
    } catch (Exception e) {
      failTask(taskId, t, 61003, "生成手帐草稿失败：" + e.getMessage());
    }
  }
}
