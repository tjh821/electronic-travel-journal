package com.traveljournal.upload.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public class UploadService extends Base {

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
}
