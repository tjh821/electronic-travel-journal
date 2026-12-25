package com.traveljournal.community.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public class CommunityService extends Base {

  public CommunityService(Data c) {
    super(c);
  }

  public Object publication() {
    c.get("journal", p("id"));
    var v = c.find("publication", p("id"));
    return v == null ? obj("postId", null, "status", "private") : v;
  }

  private ObjectNode post() {
    var rows = c.db.posts().lockPublic(p("postId"));
    check(rows.size() == 1, 71003);
    return parse(rows.get(0));
  }

  public Object reaction() {
    String k = p("postId");
    var v = post();
    var old = c.find("reaction", k);
    if (old == null) old = obj();
    for (String key : List.of("liked", "favorited")) {
      String count = key.equals("liked") ? "likes" : "favorites";
      v.put(
        count,
        v.path(count).asInt() +
          (b.path(key).asBoolean() ? 1 : 0) -
          (old.path(key).asBoolean() ? 1 : 0)
      );
    }
    c.db.posts().updatePublic(k, v.toString());
    c.put("reaction", k, "", b);
    v.setAll(b);
    return v;
  }

  public Object flagPost() {
    post();
    check(!s("reason").isBlank(), 10001);
    c.put(
      "report",
      id(),
      "",
      b
        .put("postId", p("postId"))
        .put("status", "pending")
        .put("createdAt", now())
    );
    return done();
  }
}
