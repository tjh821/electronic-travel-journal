package com.traveljournal.notebook.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public class NotebookService extends Base {

  public NotebookService(Data c) {
    super(c);
  }

  public Object listTemplates() {
    return obj("list", List.of(template()));
  }

  public Object createJournal() {
    return save(id(), 1, now());
  }

  public Object saveJournal() {
    var old = owned("journal", p("id"));
    return save(p("id"), version(old, 70002), old.path("createdAt").asLong());
  }

  private Object save(String k, int next, long created) {
    c.get("trip", trip);
    verifyTemplate();
    var ids = new HashSet<String>();
    if (b.has("draftId")) {
      var d = c.find("draft", s("draftId"));
      check(
        d != null &&
          d.path("expireAt").asLong() > now() &&
          trip.equals(d.at("/content/tripId").asText()),
        71004
      );
      check(next == 1 || b.path("confirmOverwrite").asBoolean(), 70002);
    }
    for (var block : b.path("blocks")) {
      check(ids.add(block.path("blockId").asText()), 70001);
      String type = block.path("type").asText(),
        source = block.path("sourceId").asText();
      if (
        Set.of("title", "text", "expense", "observation", "itinerary").contains(
          type
        )
      ) {
        check(!block.path("runs").isEmpty() && !block.has("materialId"), 70001);
        if (!source.isEmpty()) switch (type) {
          case "expense" -> owned("expense", source);
          case "observation" -> owned("finding", source);
          case "itinerary" -> check(
            c.get("plan", trip).findValuesAsText("stopId").contains(source),
            70006
          );
          default -> throw new Fault(70001);
        }
      } else {
        var m = c.find("material", block.path("materialId").asText());
        check(m != null && trip.equals(m.path("tripId").asText()), 70006);
        if ("route".equals(type)) check(
          block.has("routeSource") && "route".equals(m.path("source").asText()),
          70006
        );
        else check(type.equals(m.path("type").asText()), 70006);
      }
    }
    var ack = obj(
      "journalId",
      k,
      "version",
      next,
      "blockCount",
      ids.size(),
      "updatedAt",
      now()
    );
    var v = select(b, "tripId title templateId templateVersion blocks");
    v.setAll(ack);
    v.put("createdAt", created).set("template", template());
    c.put("journal", k, trip, v);
    return ack;
  }

  public Object getJournal() {
    return c.get("journal", p("id"));
  }

  public Object listJournals() {
    var all = rows("journal");
    all.replaceAll(v ->
      select(v, "journalId version blockCount updatedAt tripId title")
    );
    return page(all);
  }

  public Object removeJournal() {
    String k = p("id");
    version(c.get("journal", k), 70002);
    var pub = c.find("publication", k);
    check(
      pub == null ||
        Set.of("private", "rejected").contains(pub.path("status").asText()),
      71001
    );
    c.remove("journal", k);
    return done();
  }
}
