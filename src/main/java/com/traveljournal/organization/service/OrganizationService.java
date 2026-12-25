package com.traveljournal.organization.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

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
}
