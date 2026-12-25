package com.traveljournal.assistant.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public class AssistantService extends Base {

  public AssistantService(Data c) {
    super(c);
  }

  public Object sendMessage() {
    c.get("trip", trip);
    String key = hash(trip + ":" + s("clientMessageId"));
    var old = c.find("receipt", key);
    if (old != null) {
      check(old.path("request").equals(b), 10004);
      return old.get("reply");
    }
    var media = b.has("mediaIds") ? b.get("mediaIds") : JSON.createArrayNode();
    for (var m : media) owned("material", m.asText());
    check(!s("text").isBlank() || !media.isEmpty(), 10001);
    if (b.has("location")) check(
      profile().at("/profile/trackConsent").asBoolean(),
      63001
    );
    String rec = id(),
      input = id(),
      ack = id();
    var record = obj(
      "tripId",
      trip,
      "recordId",
      rec,
      "messageId",
      input,
      "text",
      s("text"),
      "mediaIds",
      media,
      "recordedAt",
      b.path("recordedAt").asLong(now()),
      "notes",
      List.of(),
      "version",
      1,
      "status",
      "pending"
    );
    record.setAll(select(b, "location"));
    c.put("record", rec, trip, record);
    c.put(
      "message",
      input,
      trip,
      obj(
        "messageId",
        input,
        "role",
        "user",
        "text",
        s("text"),
        "mediaIds",
        media,
        "recordId",
        rec,
        "createdAt",
        now()
      )
    );
    var message = c.put(
      "message",
      ack,
      trip,
      obj(
        "messageId",
        ack,
        "role",
        "assistant",
        "text",
        "已保存到本次旅行，尚未整理。",
        "mediaIds",
        List.of(),
        "recordId",
        rec,
        "createdAt",
        now(),
        "intent",
        "save"
      )
    );
    var reply = obj(
      "intent",
      "save",
      "message",
      message,
      "replyStyle",
      profile().get("replyStyle"),
      "inputMessageId",
      input,
      "recordState",
      "pending"
    );
    c.put("receipt", key, trip, obj("request", b, "reply", reply));
    return reply;
  }

  public Object history() {
    c.get("trip", trip);
    return page(
      c.list("message", trip, true),
      true
    );
  }

  public Object records() {
    var all = rows("record");
    all.sort(Comparator.comparingLong(v -> -v.path("recordedAt").asLong()));
    return page(all);
  }

  public Object appendNote() {
    String k = p("recordId");
    var v = c.get("record", k);
    v.put("version", version(v, 61003));
    ((ArrayNode) v.get("notes")).add(s("note"));
    return c.put("record", k, v.path("tripId").asText(), v);
  }

  public Object removeRecord() {
    String k = p("recordId");
    var v = c.get("record", k);
    version(v, 61003);
    String t = v.path("tripId").asText();
    c.remove("record", k);
    for (var m : c.list("message", t))
      if (k.equals(m.path("recordId").asText())) {
        m.put("text", "[记录已删除]").putNull("recordId").putArray("mediaIds");
        c.put("message", m.path("messageId").asText(), t, m);
      }
    invalidate(t);
    return done();
  }
}
