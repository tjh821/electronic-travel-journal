package com.traveljournal.common;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public abstract class Base {

  protected final Data c;
  protected final ObjectNode b;
  protected final String trip;

  protected Base(Data c) {
    this.c = c;
    b = c.body;
    trip = c.params.getOrDefault("tripId", s("tripId"));
  }

  protected String s(String name) {
    return b.path(name).asText("");
  }

  protected String p(String name) {
    return c.params.get(name);
  }

  protected ObjectNode profile() {
    return c.get("profile", c.user);
  }

  protected ObjectNode done() {
    return obj("done", true, "updatedAt", now());
  }

  protected ObjectNode owned(String table, String key) {
    var v = c.get(table, key);
    check(trip.equals(v.path("tripId").asText()), 70006);
    return v;
  }

  protected int version(ObjectNode v, int code) {
    int old = v.path("version").asInt();
    check(
      old == Integer.parseInt(c.params.getOrDefault("version", s("version"))),
      code
    );
    return old + 1;
  }

  protected ObjectNode select(JsonNode v, String keys) {
    var out = obj();
    for (String key : keys.split(" ")) if (v.has(key)) out.set(key, v.get(key));
    return out;
  }

  protected List<ObjectNode> rows(String table) {
    c.get("trip", trip);
    return c.list(table, trip);
  }

  protected ObjectNode page(List<ObjectNode> all) {
    return page(all, false);
  }

  protected ObjectNode page(List<ObjectNode> all, boolean history) {
    for (String key : List.of(
      "category",
      "status",
      "taskType",
      "type",
      "poiId"
    ))
      if (p(key) != null) all.removeIf(
        v -> !p(key).equals(v.path(key).asText())
      );
    if ("update_asc".equals(p("sort"))) Collections.reverse(all);
    int n = Integer.parseInt(c.params.getOrDefault("pageNum", "1")),
      size = Integer.parseInt(c.params.getOrDefault("pageSize", "10")),
      count = all.size();
    int start = (int) Math.min(count, (long) (n - 1) * size);
    var slice = all.subList(start, Math.min(start + size, count));
    if (history) Collections.reverse(slice);
    return obj(
      "list",
      slice,
      "total",
      count,
      "pages",
      (count + size - 1) / size,
      "pageNum",
      n,
      "pageSize",
      size
    );
  }

  protected ObjectNode template() {
    return obj(
      "templateId",
      "tpl_clean",
      "templateVersion",
      1,
      "name",
      "清简旅行志",
      "background",
      "#FFFFFF",
      "titleSize",
      32,
      "textSize",
      18,
      "textColor",
      "#213547",
      "gap",
      16,
      "padding",
      32
    );
  }

  protected void verifyTemplate() {
    check(
      "tpl_clean".equals(s("templateId")) &&
        b.path("templateVersion").asInt() == 1,
      70005
    );
  }

  protected void invalidate(String t) {
    c.db.documents("draft").removeTrip(c.user, t);
  }

  /** Creates a durable queued task; background workers pick it up within ~1s. */
  protected ObjectNode enqueue(String taskType, String tripKey, ObjectNode input) {
    String k = id();
    var task = obj(
      "taskId", k, "tripId", tripKey, "taskType", taskType, "status", "queued",
      "progress", 0, "errorCode", null, "errorMessage", null, "retryAfterSec", 2,
      "result", null, "input", input,
      "createdAt", now(), "updatedAt", now()
    );
    c.put("task", k, tripKey, task);
    return task;
  }

  protected ObjectNode taskAck(ObjectNode task) {
    return obj(
      "taskId", task.path("taskId").asText(),
      "taskType", task.path("taskType").asText(),
      "status", task.path("status").asText()
    );
  }
}
