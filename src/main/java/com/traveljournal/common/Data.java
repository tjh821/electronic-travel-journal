package com.traveljournal.common;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import com.traveljournal.common.persistence.JournalStore;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

public class Data {

  public static final ObjectMapper JSON = new ObjectMapper();
  public final JournalStore db;
  public String user = "",
    role = "",
    device,
    token;
  public ObjectNode body = obj();
  public Map<String, String> params = new HashMap<>();

  public Data(JournalStore db) {
    this.db = db;
  }

  public static long now() {
    return System.currentTimeMillis() / 1000;
  }

  public static String id() {
    return UUID.randomUUID().toString().replace("-", "");
  }

  public static String hash(String s) {
    try {
      return HexFormat.of().formatHex(
        MessageDigest.getInstance("SHA-256").digest(
          s.getBytes(StandardCharsets.UTF_8)
        )
      );
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  public static ObjectNode obj(Object... pairs) {
    var o = JSON.createObjectNode();
    for (int i = 0; i < pairs.length; i += 2) o.set(
      (String) pairs[i],
      JSON.valueToTree(pairs[i + 1])
    );
    return o;
  }

  public static ObjectNode parse(String s) {
    try {
      return (ObjectNode) JSON.readTree(s);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  public static class Fault extends RuntimeException {

    public final int code;
    public final Integer retryAfter;

    public Fault(int code) {
      this(code, null);
    }

    public Fault(int code, Integer retryAfter) {
      this.code = code;
      this.retryAfter = retryAfter;
    }
  }

  public static void check(boolean ok, int code) {
    if (!ok) throw new Fault(code);
  }

  public ObjectNode find(String table, String key) {
    var row = db.documents(table).findOwned(user, key);
    return row == null ? null : parse(row.body);
  }

  public ObjectNode get(String table, String key) {
    var row = find(table, key);
    check(
      row != null,
      switch (table) {
        case "trip" -> 52001;
        case "journal" -> 70007;
        case "material" -> 53007;
        case "task" -> 60007;
        case "track" -> 63003;
        case "poi" -> 51001;
        default -> 10404;
      }
    );
    return row;
  }

  public List<ObjectNode> list(String table, String trip) {
    return list(table, trip, false);
  }

  public List<ObjectNode> list(String table, String trip, boolean bySequence) {
    var result = new ArrayList<ObjectNode>();
    for (var row : db.documents(table).listOwned(user, trip, bySequence)) {
      result.add(parse(row.body));
    }
    return result;
  }

  public ObjectNode put(
    String table,
    String key,
    String trip,
    ObjectNode value
  ) {
    db.documents(table).upsert(user, key, trip, value.toString());
    return value;
  }

  public void remove(String table, String key) {
    db.documents(table).removeOwned(user, key);
  }
}
