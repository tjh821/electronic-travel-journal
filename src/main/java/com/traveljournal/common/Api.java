package com.traveljournal.common;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import com.traveljournal.common.entity.IdempotencyEntity;
import com.traveljournal.common.mapper.IdempotencyMapper;
import com.traveljournal.common.persistence.JournalStore;
import com.traveljournal.common.security.SessionResponseCache;
import com.traveljournal.user.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class Api {

  private final JournalStore db;
  private final IdempotencyMapper requests;
  private final SessionService sessions;
  private final SessionResponseCache sessionCache;
  static final JsonNode spec;

  static {
    try (var stream = Api.class.getResourceAsStream("/contract.json")) {
      spec = JSON.readTree(stream);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  public Api(
    JournalStore db,
    IdempotencyMapper requests,
    SessionService sessions,
    SessionResponseCache sessionCache
  ) {
    this.sessionCache = sessionCache;
    this.requests = requests;
    this.sessions = sessions;
    this.db = db;
  }

  public static ObjectNode response(
    int code,
    Object data,
    HttpServletRequest r
  ) {
    return obj(
      "code",
      code,
      "message",
      code == 0
        ? "success"
        : spec
            .path("errors")
            .path("" + code)
            .path(1)
            .asText("请求失败"),
      "traceId",
      Optional.ofNullable(r.getHeader("X-Request-Id")).orElseGet(Data::id),
      "timestamp",
      now(),
      "data",
      data
    );
  }

  private JsonNode canonical(JsonNode v) {
    if (v.isArray()) {
      var a = JSON.createArrayNode();
      v.forEach(x -> a.add(canonical(x)));
      return a;
    }
    if (!v.isObject()) return v;
    var out = obj();
    var names = new TreeSet<String>();
    v.fieldNames().forEachRemaining(names::add);
    for (String k : names) out.set(k, canonical(v.get(k)));
    return out;
  }

  private void validate(JsonNode s, JsonNode v) {
    if (s.has("$ref")) s = spec
      .path("schemas")
      .path(s.get("$ref").asText().split("/")[3]);
    if (v.isNull() && s.path("nullable").asBoolean()) return;
    for (var part : s.path("allOf")) validate(part, v);
    if (s.has("oneOf")) {
      boolean any = false;
      for (var part : s.get("oneOf")) {
        try {
          validate(part, v);
          any = true;
          break;
        } catch (Fault ignored) {}
      }
      check(any, 10001);
    }
    if (s.has("enum")) check(
      JSON.convertValue(s.get("enum"), List.class).contains(v.asText()),
      10001
    );
    switch (s.path("type").asText()) {
      case "object" -> {
        check(v.isObject(), 10001);
        for (var k : s.path("required")) check(v.has(k.asText()), 10002);
        var keys = v.fieldNames();
        while (keys.hasNext()) {
          String k = keys.next();
          check(s.path("properties").has(k), 10001);
          validate(s.path("properties").get(k), v.get(k));
        }
      }
      case "array" -> {
        check(
          v.isArray() &&
            v.size() >= s.path("minItems").asInt() &&
            v.size() <= s.path("maxItems").asInt(Integer.MAX_VALUE),
          10001
        );
        for (var item : v) validate(s.get("items"), item);
      }
      case "boolean" -> check(v.isBoolean(), 10001);
      case "integer", "number" -> {
        check(
          v.isNumber() &&
            v.asDouble() >= s.path("minimum").asDouble(-Double.MAX_VALUE) &&
            v.asDouble() <= s.path("maximum").asDouble(Double.MAX_VALUE),
          10001
        );
        if (s.path("type").asText().equals("integer")) check(
          v.isIntegralNumber() &&
            v.canConvertToLong() &&
            (!s.path("format").asText().equals("int32") || v.canConvertToInt()),
          10001
        );
      }
      case "string" -> {
        var str = v.asText();
        int len = str.codePointCount(0, str.length());
        check(
          v.isTextual() &&
            len >= s.path("minLength").asInt() &&
            len <= s.path("maxLength").asInt(Integer.MAX_VALUE) &&
            (!s.has("pattern") || str.matches(s.get("pattern").asText())),
          10001
        );
        if (s.path("format").asText().equals("date")) java.time.LocalDate.parse(
          str
        );
      }
    }
  }

  String header(HttpServletRequest r, String key) {
    String v = r.getHeader(key);
    check(v != null && !v.isBlank(), 10002);
    check(v.length() <= 128, 10001);
    return v;
  }

  private void authenticate(
    Data c,
    String op,
    String raw,
    boolean guestAllowed,
    boolean lockAccount
  ) {
    var identity = sessions.authenticate(raw, c.device);
    c.user = identity.account();
    c.role = identity.role();
    if (guestAllowed) return;
    check(op.equals("logout") || "user".equals(identity.role()), 40005);
    // 只有写请求才需要账号行锁串行化；读请求（如轮询 GET /tasks/{id}）
    // 不能等待后台任务持有的账号锁，否则会锁超时并返回 10500。
    if (lockAccount) db.lockAccount(c.user);
  }

  @Transactional(isolation = Isolation.READ_COMMITTED)
  public Object execute(
    String op,
    HttpServletRequest r,
    Map<String, String> path,
    JsonNode body,
    Function<Data, Object> action
  ) {
    var c = new Data(db);
    var rule = spec.get(op);
    header(r, "X-Client");
    header(r, "X-Request-Id");
    c.device = header(r, "X-Device-Id");
    check(
      r.getHeader("X-API-Version") == null ||
        "v1".equals(r.getHeader("X-API-Version")),
      10001
    );
    c.params.putAll(path);
    for (var p : rule.path("params")) {
      String name = p.get("name").asText(),
        v = r.getParameter(name);
      if (v == null) {
        check(!p.path("required").asBoolean(), 10002);
        continue;
      }
      String type = p.at("/schema/type").asText();
      validate(
        p.get("schema"),
        switch (type) {
          case "integer" -> IntNode.valueOf(Integer.parseInt(v));
          case "number" -> DecimalNode.valueOf(new BigDecimal(v));
          case "boolean" -> {
            check(Set.of("true", "false").contains(v), 10001);
            yield BooleanNode.valueOf(Boolean.parseBoolean(v));
          }
          default -> TextNode.valueOf(v);
        }
      );
      c.params.put(name, v);
    }
    if (rule.has("schema")) {
      check(body != null, 10002);
      validate(rule.get("schema"), body);
      c.body = (ObjectNode) body;
    } else check(body == null, 10001);
    boolean write = rule.path("write").asBoolean();
    boolean issuesTokens =
      op.equals("guest") || op.equals("refresh") || op.equals("verifyLogin");
    var auth = Optional.ofNullable(r.getHeader("Authorization")).orElse("");
    String raw = auth.startsWith("Bearer ") ? auth.substring(7) : "";
    c.token = hash(raw);
    boolean guestAllowed = "用户或游客令牌".equals(rule.path("access").asText());
    if (
      !op.equals("logout") && !"免登录".equals(rule.path("access").asText())
    ) {
      authenticate(c, op, raw, guestAllowed, write);
    }
    String key = null;
    if (write) {
      key = hash(
        obj(
          "owner",
          c.user.isEmpty() ? c.device : c.user,
          "path",
          r.getRequestURI(),
          "op",
          op,
          "session",
          op.equals("logout") ? c.token : "",
          "key",
          header(r, "Idempotency-Key")
        ).toString()
      );
      var fingerprint = hash(
        obj(
          "params",
          new TreeMap<>(c.params),
          "body",
          canonical(c.body)
        ).toString()
      );
      requests.deleteExpired(key, now());
      requests.reserve(key, fingerprint, now() + 86400);
      var saved = requests.lock(key);
      check(fingerprint.equals(saved.fingerprint), 10004);
      if (saved.response != null) {
        var cached = issuesTokens
          ? sessionCache.open(key, saved.response)
          : parse(saved.response);
        return response(0, cached, r);
      }
    }
    if (op.equals("logout")) authenticate(c, op, raw, false, write);

    var data = action.apply(c);
    if (write) {
      var result = new IdempotencyEntity();
      result.keyHash = key;
      result.response = issuesTokens
        ? sessionCache.seal(key, data.toString())
        : data.toString();
      requests.updateById(result);
    }
    return response(0, data, r);
  }
}
