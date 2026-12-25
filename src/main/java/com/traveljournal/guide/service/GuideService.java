package com.traveljournal.guide.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public class GuideService extends Base {

  public GuideService(Data c) {
    super(c);
  }

  public Object addSamples() {
    c.get("trip", trip);
    boolean consent = profile().at("/profile/trackConsent").asBoolean();
    for (var v : b.get("samples")) {
      check(
        consent ||
          Set.of("manual", "checkin").contains(v.path("source").asText()),
        63001
      );
      String k = hash(trip + ":" + v.path("sampleId").asText());
      if (c.find("sample", k) == null) c.put("sample", k, trip, (ObjectNode) v);
    }
    return done();
  }

  public Object buildTrack() {
    c.get("trip", trip);
    var old = c.find("track", trip);
    check(
      (old == null ? 0 : old.path("version").asInt()) ==
        b.path("baseVersion").asInt(),
      63005
    );
    check(
      rows("sample")
        .stream()
        .map(v -> v.get("point"))
        .distinct()
        .count() >= 2,
      63003
    );
    for (var task : rows("task"))
      check(
        !(
          "track".equals(task.path("taskType").asText()) &&
          Set.of("queued", "running").contains(task.path("status").asText())
        ),
        63005
      );
    String k = id();
    var ack = obj("taskId", k, "taskType", "track", "status", "queued");
    var task = ack
      .deepCopy()
      .put("tripId", trip)
      .put("progress", 0)
      .putNull("errorCode")
      .putNull("errorMessage")
      .put("retryAfterSec", 2)
      .putNull("result")
      .put("createdAt", now())
      .put("updatedAt", now());
    c.put("task", k, trip, task);
    return ack;
  }

  public Object getTrack() {
    return c.get("track", trip);
  }

  public Object editTrack() {
    var v = c.get("track", trip);
    check(
      rows("task")
        .stream()
        .noneMatch(
          t ->
            "track".equals(t.path("taskType").asText()) &&
            "queued".equals(t.path("status").asText())
        ),
      63005
    );
    v.put("version", version(v, 63005));
    return save(v, (ArrayNode) b.get("points"));
  }

  private ObjectNode save(ObjectNode v, ArrayNode points) {
    double d = 0;
    for (int i = 1; i < points.size(); i++) {
      var a = points.get(i - 1);
      var z = points.get(i);
      double x = Math.toRadians(a.path("lat").asDouble()),
        y = Math.toRadians(z.path("lat").asDouble()),
        delta = Math.toRadians(
          z.path("lng").asDouble() - a.path("lng").asDouble()
        );
      double h =
        Math.pow(Math.sin((y - x) / 2), 2) +
        Math.cos(x) * Math.cos(y) * Math.pow(Math.sin(delta / 2), 2);
      d += 12742000 * Math.asin(Math.sqrt(Math.min(1, h)));
    }
    v.set("points", points);
    return c.put("track", trip, trip, v.put("distanceM", Math.round(d)));
  }

  public void process(String k) {
    var t = c.get("task", k);
    if (!"queued".equals(t.path("status").asText())) return;
    var samples = rows("sample");
    samples.sort(Comparator.comparingLong(v -> v.path("sampledAt").asLong()));
    var points = JSON.createArrayNode();
    int stops = 0,
      added = 0;
    for (var sample : samples) {
      var pt = sample.get("point");
      if (
        points.isEmpty() || !pt.equals(points.get(points.size() - 1))
      ) points.add(pt);
      if (
        sample.path("staySec").asInt() > 0 ||
        "checkin".equals(sample.path("source").asText())
      ) stops++;
      if (sample.path("added").asBoolean()) added++;
    }
    var v = c.find("track", trip);
    if (v == null) v = obj("trackId", id());
    var result = save(
      v
        .put("version", v.path("version").asInt() + 1)
        .put("stopCount", stops)
        .put("addedCount", added),
      points
    );
    t.set("result", obj("trackResult", result));
    c.put(
      "task",
      k,
      trip,
      t
        .put("progress", 100)
        .put("updatedAt", now())
        .put("status", "succeeded")
        .putNull("retryAfterSec")
    );
  }
}
