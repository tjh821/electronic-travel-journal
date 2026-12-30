package com.traveljournal.assistant.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.ai.TravelAi;
import com.traveljournal.common.*;
import com.traveljournal.organization.service.OrganizationService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;
import java.util.regex.*;

public class AssistantService extends Base {

  private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
  private static final Pattern AMOUNT = Pattern.compile(
    "(\\d+(?:\\.\\d{1,2})?)\\s*(块钱|元|块|人民币|美元|欧元|日元|港币|USD|CNY|EUR|JPY|HKD|RMB|\\$|¥|￥)"
  );
  private static final Pattern NUM = Pattern.compile("(\\d+(?:\\.\\d{1,2})?)");
  private static final Pattern PEOPLE = Pattern.compile("([0-9]+|[一二两三四五六七八九十]+)\\s*个?人");
  private static final Pattern BOOK = Pattern.compile(
    "(记账|记一笔|记个账|记一下账|记笔账|记入账本|入账|记到账本|记录这笔消费)"
  );
  private static final Pattern EXPLICIT_BOOK = Pattern.compile(
    "(记账|记一笔|记个账|记一下账|记笔账|记入账本|入账|记到账本|记录这笔消费|帮我记|给我记|记下来|记录一下)"
  );
  private static final Pattern SPLIT_CUE = Pattern.compile(
    "(个人|我自己|自己付|单独|各自|均摊|平摊|AA|aa|分摊|平分|一起付|对半|请客)"
  );
  private static final Pattern PEOPLE_CUE = Pattern.compile(
    "([0-9]+|[一二两三四五六七八九十]+)\\s*个?人|我俩|咱俩|我们俩|两个人|二人|情侣|我自己|我个人|个人承担|自己付|各自|单独付"
  );
  private static final Pattern AI_COMMAND_CUE = Pattern.compile(
    "(整理|归类|归纳|汇总|手帐|手账|生成|撰写|写一篇|风格|语气|回复|说话|记账|记一笔|记一下|记下来|入账|记到|帮我记|请帮我|麻烦)"
  );
  private static final Pattern CUE_ANY = Pattern.compile("(回复|说话|语气|风格|切换|以后)");
  private static final Pattern GENERATE_CUE = Pattern.compile("(写|生成|做|制作|整理成|导出).*(手帐|手账)");

  public AssistantService(Data c) {
    super(c);
  }

  private String replyStyle() {
    return profile().path("replyStyle").asText("warm");
  }

  // ------------------------------------------------------------------ send 16.1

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
    ObjectNode reply = route(s("text").trim(), media);
    c.put("receipt", key, trip, obj("request", b, "reply", reply));
    return reply;
  }

  private ObjectNode route(String text, JsonNode media) {
    String style = detectStyle(text);
    if (style != null) {
      var v = profile();
      v.put("replyStyle", style);
      v.put("version", v.path("version").asInt() + 1);
      c.put("profile", c.user, "", v);
      String say = switch (style) {
        case "concise" -> "好的，之后我会用简洁客观的方式回复你。";
        case "frugal" -> "好的，之后我会用理性节约的方式陪你规划。";
        default -> "好的，之后我会用更暖心的方式陪你聊天。";
      };
      ObjectNode um = storeUser(trip, text, media, null);
      ObjectNode am = storeAssistant(trip, say, "style", null, null, null, null);
      return obj(
        "intent", "style", "message", am, "replyStyle", replyStyle(),
        "inputMessageId", um.get("messageId").asText(), "target", "home"
      );
    }

    if (OrganizationService.isOrganizeCommand(text)) {
      ObjectNode um = storeUser(trip, text, media, null);
      String inputId = um.get("messageId").asText();
      String scope = "trip";
      String date = null;
      LocalDate today = LocalDate.now(ZONE);
      if (text.contains("今天") || text.contains("今日")) {
        scope = "date";
        date = today.toString();
      } else if (text.contains("昨天")) {
        scope = "date";
        date = today.minusDays(1).toString();
      }
      ObjectNode task = new OrganizationService(c).createOrganize(inputId, scope, List.of(), date, null);
      String taskId = task.get("taskId").asText();
      ObjectNode am = storeAssistant(trip, "正在按你的指令整理记录。", "organize", null, taskId, "organization", null);
      return obj(
        "intent", "organize", "message", am, "replyStyle", replyStyle(),
        "inputMessageId", inputId, "recordState", "processing",
        "task", taskAck(task), "target", "organization", "targetId", taskId
      );
    }

    boolean bookCue = EXPLICIT_BOOK.matcher(text).find();
    ObjectNode ai = null;
    if (bookCue) ai = TravelAi.analyze(text, false);
    String aiIntent = ai == null ? "" : ai.path("intent").asText("");
    if (bookCue || ("expense".equals(aiIntent) && EXPLICIT_BOOK.matcher(text).find())) {
      ObjectNode um = storeUser(trip, text, media, null);
      String inputId = um.get("messageId").asText();
      ObjectNode payload = parseExpense(text, true);
      if (ai != null) applyAiExpense(payload, ai.path("expense"), text, true);
      List<String> missing = missingFields(payload);
      if (missing.isEmpty()) {
        String eid = bookExpense(trip, payload, null);
        String say = "已将" + amountText(payload) + "的" + categoryText(payload) + "记入账本。";
        ObjectNode am = storeAssistant(trip, say, "expense", null, null, eid, null);
        return obj(
          "intent", "expense", "message", am, "replyStyle", replyStyle(),
          "inputMessageId", inputId, "target", "ledger", "targetId", eid, "recordState", "booked"
        );
      }
      String summary = "将这笔消费记入账本（金额 " +
        (payload.has("amountMinor") ? amountText(payload) + " " + payload.path("currency").asText() : "待补充") +
        "），尚未写入。";
      ObjectNode pending = makePending(trip, "expense", payload, missing, summary, inputId, null);
      ObjectNode am = storeAssistant(trip, followUp(payload, missing), "expense", null, null, null, pending);
      return obj(
        "intent", "expense", "message", am, "replyStyle", replyStyle(),
        "inputMessageId", inputId, "recordState", "pending", "pending", pending
      );
    }

    if (ai == null && AI_COMMAND_CUE.matcher(text).find()) {
      ai = TravelAi.analyze(text, false);
      aiIntent = ai == null ? "" : ai.path("intent").asText("");
    }
    if (GENERATE_CUE.matcher(text).find() || "generate".equals(aiIntent)) {
      ObjectNode um = storeUser(trip, text, media, null);
      String inputId = um.get("messageId").asText();
      var tasks = c.list("task", trip);
      tasks.sort(Comparator.comparingLong(v -> -v.path("updatedAt").asLong()));
      String batchId = null;
      for (var t : tasks) {
        if ("organize".equals(t.path("taskType").asText()) && "succeeded".equals(t.path("status").asText())) {
          String b = t.path("result").path("organizeResult").path("batchId").asText("");
          if (!b.isEmpty()) { batchId = b; break; }
        }
      }
      if (batchId != null) {
        String say = "已经整理好素材了，到生成页确认后就能生成手帐。";
        ObjectNode am = storeAssistant(trip, say, "generate", null, null, "journal", null);
        return obj(
          "intent", "generate", "message", am, "replyStyle", replyStyle(),
          "inputMessageId", inputId, "recordState", "organized", "target", "journal", "targetId", batchId
        );
      }
      String say = "还没有整理好的记录，先说“整理一下”，我再来帮你生成手帐。";
      ObjectNode am = storeAssistant(trip, say, "clarify", null, null, null, null);
      return obj(
        "intent", "clarify", "message", am, "replyStyle", replyStyle(),
        "inputMessageId", inputId, "recordState", "pending"
      );
    }

    // default: let AI decide record-vs-chat and write a natural reply; record notes still use A-group raw saving
    boolean hasMedia = media.size() > 0 || (b.has("localMedia") && b.get("localMedia").isArray() && b.get("localMedia").size() > 0);
    ObjectNode chat = null;
    if (!hasMedia) {
      JsonNode tr = c.get("trip", trip);
      StringBuilder ctx = new StringBuilder();
      ctx.append("目的地：").append(tr.path("destination").asText("未定"));
      ctx.append("；天数：").append(tr.path("days").asInt(0)).append(" 天");
      if (tr.hasNonNull("startDate")) ctx.append("；出发日期：").append(tr.path("startDate").asText());
      if (tr.has("travelers")) ctx.append("；人数：").append(tr.path("travelers").asInt()).append(" 人");
      chat = TravelAi.chat(text, replyStyle(), ctx.toString());
      if (chat != null) {
        String aiReply = chat.path("reply").asText("").trim();
        if (aiReply.length() > 500) aiReply = aiReply.substring(0, 500);
        if (!chat.path("save").asBoolean(true) && !aiReply.isBlank()) {
          ObjectNode um = storeUser(trip, text, media, null);
          ObjectNode am = storeAssistant(trip, aiReply, "clarify", null, null, null, null);
          return obj(
            "intent", "clarify", "message", am, "replyStyle", replyStyle(),
            "inputMessageId", um.get("messageId").asText()
          );
        }
        chat.put("reply", aiReply);
      }
    }

    // plain save (A-group behaviour)
    String ackText = chat == null ? "" : chat.path("reply").asText("").trim();
    if (ackText.isBlank()) ackText = "已保存到本次旅行，尚未整理。";
    String rec = id(),
      input = id(),
      ack = id();
    var record = obj(
      "tripId", trip, "recordId", rec, "messageId", input, "text", s("text"),
      "mediaIds", media, "recordedAt", b.path("recordedAt").asLong(now()),
      "notes", List.of(), "version", 1, "status", "pending"
    );
    record.setAll(select(b, "location"));
    c.put("record", rec, trip, record);
    c.put(
      "message", input, trip,
      obj(
        "messageId", input, "role", "user", "text", s("text"), "mediaIds", media,
        "recordId", rec, "createdAt", now()
      )
    );
    var message = c.put(
      "message", ack, trip,
      obj(
        "messageId", ack, "role", "assistant", "text", ackText,
        "mediaIds", List.of(), "recordId", rec, "createdAt", now(), "intent", "save"
      )
    );
    var reply = obj(
      "intent", "save", "message", message, "replyStyle", replyStyle(), "inputMessageId", input,
      "recordState", "pending"
    );
    return reply;
  }

  // ------------------------------------------------------------------ 16.3

  public Object answerCommand() {
    String commandId = p("commandId");
    ObjectNode cmd = c.find("command", commandId);
    check(cmd != null, 61002);
    String t = cmd.path("tripId").asText();
    ObjectNode tr = c.get("trip", t);
    check(cmd.path("expireAt").asLong() > now(), 61002);
    check("pending".equals(cmd.path("status").asText()), 61002);
    check(cmd.path("version").asInt() == tr.path("version").asInt(), 52002);
    String decision = s("decision");
    String intent = cmd.path("intent").asText("expense");
    String recordId = cmd.path("recordId").asText("");
    String supplement = b.hasNonNull("supplement") ? s("supplement").trim() : "";
    String userText = decision.equals("cancel") ? "取消" : "确认" + (supplement.isEmpty() ? "" : "：" + supplement);
    ObjectNode um = storeUser(t, userText, JSON.createArrayNode(), recordId.isEmpty() ? null : recordId);
    String inputId = um.get("messageId").asText();

    if (decision.equals("cancel")) {
      cmd.put("status", "cancelled").put("updatedAt", now());
      c.put("command", commandId, t, cmd);
      ObjectNode am = storeAssistant(t, "好的，已取消，未作任何变更。", intent, recordId.isEmpty() ? null : recordId, null, null, null);
      return obj(
        "intent", intent, "message", am, "replyStyle", replyStyle(), "inputMessageId", inputId
      );
    }

    ObjectNode payload = (ObjectNode) cmd.path("payload").deepCopy();
    if (!supplement.isEmpty()) {
      ObjectNode extra = parseExpense(supplement, false);
      ObjectNode ai = TravelAi.analyze(supplement, true);
      if (ai != null) applyAiExpense(extra, ai.path("expense"), supplement, false);
      for (String f : List.of("amountMinor", "currency", "occurredAt", "category", "splitMode", "splitCount")) {
        if ((!payload.has(f) || payload.get(f).isNull()) && extra.has(f)) payload.set(f, extra.get(f));
      }
      if ("equal".equals(payload.path("splitMode").asText()) &&
        (!payload.has("splitCount") || payload.path("splitCount").asInt() < 1) && extra.path("splitCount").asInt() > 0)
        payload.put("splitCount", extra.path("splitCount").asInt());
    }
    List<String> missing = missingFields(payload);
    if (!missing.isEmpty()) {
      cmd.set("payload", payload);
      cmd.put("expireAt", now() + 900).put("updatedAt", now());
      cmd.set("missingFields", JSON.valueToTree(missing));
      cmd.put("summary", "将这笔消费记入账本，仍缺少：" + String.join("、", missing) + "。");
      c.put("command", commandId, t, cmd);
      String ask = followUp(payload, missing);
      ObjectNode pending = obj(
        "commandId", commandId, "summary", cmd.path("summary").asText(), "missingFields", cmd.get("missingFields"),
        "expireAt", cmd.path("expireAt").asLong()
      );
      ObjectNode am = storeAssistant(t, ask, intent, recordId.isEmpty() ? null : recordId, null, null, pending);
      return obj(
        "intent", intent, "message", am, "replyStyle", replyStyle(), "inputMessageId", inputId,
        "pending", pending
      );
    }

    // Everything is clear: book exactly once.
    String eid = bookExpense(t, payload, recordId.isEmpty() ? null : recordId);
    cmd.set("payload", payload);
    cmd.putArray("missingFields");
    cmd.put("status", "done").put("targetId", eid).put("updatedAt", now());
    cmd.put("summary", "将这笔消费记入账本。");
    c.put("command", commandId, t, cmd);
    String say = "已将" + amountText(payload) + "的" + categoryText(payload) + "记入账本。";
    ObjectNode am = storeAssistant(t, say, intent, recordId.isEmpty() ? null : recordId, null, eid, null);
    return obj(
      "intent", intent, "message", am, "replyStyle", replyStyle(), "inputMessageId", inputId,
      "target", "ledger", "targetId", eid, "recordState", "booked"
    );
  }

  private ObjectNode makePending(
    String t, String intent, ObjectNode payload, List<String> missing, String summary, String requestMessageId, String recordId
  ) {
    long expire = now() + 900;
    String commandId = "cmd_" + id().substring(0, 16);
    ObjectNode cmd = obj(
      "commandId", commandId, "tripId", t, "intent", intent, "payload", payload,
      "missingFields", missing, "summary", summary, "status", "pending", "expireAt", expire,
      "version", c.get("trip", t).path("version").asInt(), "requestMessageId", requestMessageId,
      "createdAt", now(), "updatedAt", now()
    );
    if (recordId != null) cmd.put("recordId", recordId);
    c.put("command", commandId, t, cmd);
    return obj("commandId", commandId, "summary", summary, "missingFields", missing, "expireAt", expire);
  }

  // ------------------------------------------------------------------ helpers

  private ObjectNode storeUser(String t, String text, JsonNode media, String recordId) {
    String id = id();
    ObjectNode m = obj(
      "messageId", id, "role", "user", "text", text, "mediaIds", media == null ? List.of() : media.deepCopy(),
      "recordId", recordId, "createdAt", now()
    );
    if (recordId == null) m.putNull("recordId");
    return c.put("message", id, t, m);
  }

  private ObjectNode storeAssistant(
    String t, String text, String intent, String recordId, String taskId, String targetId, ObjectNode pending
  ) {
    String id = id();
    ObjectNode m = obj(
      "messageId", id, "role", "assistant", "text", text, "mediaIds", List.of(),
      "recordId", recordId, "createdAt", now(), "intent", intent
    );
    if (recordId == null) m.putNull("recordId");
    if (taskId != null) m.put("taskId", taskId);
    if (targetId != null) m.put("targetId", targetId);
    if (pending != null) m.set("pending", pending.deepCopy());
    return c.put("message", id, t, m);
  }

  private String bookExpense(String t, ObjectNode payload, String recordId) {
    int amount = payload.path("amountMinor").asInt();
    check(amount > 0, 62001);
    String currency = payload.path("currency").asText("");
    check(!currency.isBlank(), 62001);
    var budget = c.find("budget", t);
    if (budget != null) check(currency.equals(budget.path("currency").asText()), 62003);
    String mode = payload.path("splitMode").asText("");
    int count = payload.path("splitCount").asInt();
    int travelers = c.get("trip", t).path("travelers").asInt();
    check(
      ("personal".equals(mode) && count == 1) || ("equal".equals(mode) && count >= 1 && count <= travelers),
      62001
    );
    String eid = "exp_" + id().substring(0, 16);
    String note = payload.path("note").asText("");
    if (note.length() > 300) note = note.substring(0, 300);
    ObjectNode e = obj(
      "expenseId", eid, "tripId", t, "amountMinor", amount, "currency", currency,
      "category", payload.path("category").asText("other"), "occurredAt", payload.path("occurredAt").asLong(now()),
      "note", note, "splitMode", mode, "splitCount", count, "source", "assistant",
      "updatedAt", now(), "version", 1
    );
    if (recordId != null) e.put("recordId", recordId);
    c.put("expense", eid, t, e);
    if (recordId != null) {
      ObjectNode rec = c.find("record", recordId);
      if (rec != null) {
        rec.put("status", "booked").put("expenseId", eid);
        c.put("record", recordId, t, rec);
      }
    }
    invalidate(t);
    return eid;
  }

  private static String detectStyle(String text) {
    if (text.length() > 80) return null;
    for (String warm : List.of("暖心陪伴", "理性节约", "简洁客观")) {
      if (text.contains(warm)) return warm.equals("暖心陪伴") ? "warm" : warm.equals("理性节约") ? "frugal" : "concise";
    }
    if (!CUE_ANY.matcher(text).find()) return null;
    if (any(text, "简洁", "简短", "客观", "精炼", "别啰嗦", "少一点", "简短点")) return "concise";
    if (any(text, "理性", "节约", "省钱", "节省", "精打细算", "省一点")) return "frugal";
    if (any(text, "暖心", "温暖", "温柔", "贴心", "陪伴", "暖一点")) return "warm";
    return null;
  }

  private static boolean any(String t, String... k) {
    for (String x : k) if (t.contains(x)) return true;
    return false;
  }

  /**
   * Merge DeepSeek-extracted expense slots into a rule-parsed payload. AI only fills gaps with
   * explicitly stated facts; split fields additionally require an explicit split/people cue so an
   * ambiguous sentence can never be silently booked.
   */
  private static void applyAiExpense(ObjectNode payload, JsonNode exp, String text, boolean defaults) {
    if (exp == null || !exp.isObject()) return;
    JsonNode am = exp.get("amountMinor");
    if ((!payload.hasNonNull("amountMinor") || payload.path("amountMinor").asInt() <= 0) && am != null && am.isNumber()) {
      int v = am.asInt();
      if (v > 0) payload.put("amountMinor", v);
    }
    String cur = exp.path("currency").asText("");
    if (
      (!payload.hasNonNull("currency") || payload.path("currency").asText("").isBlank()) &&
      Set.of("CNY", "USD", "EUR", "JPY", "HKD").contains(cur)
    ) payload.put("currency", cur);
    long occurred = exp.path("occurredAt").asLong(0);
    boolean explicitTime = Pattern.compile(
      "(今天|今日|昨晚|昨天晚上|昨天|前天|刚才|刚刚|现在|上周|上个月|\\d{4}-\\d{2}-\\d{2}|\\d{1,2}月\\d{1,2}[日号])"
    ).matcher(text).find();
    if (occurred > 1_500_000_000L && occurred <= now() + 86400 &&
      (!payload.hasNonNull("occurredAt") || (defaults && explicitTime))) {
      payload.put("occurredAt", occurred);
    }
    String cat = exp.path("category").asText("");
    if (
      Set.of("transport", "lodging", "food", "ticket", "other").contains(cat) &&
      (!payload.hasNonNull("category") || "other".equals(payload.path("category").asText()))
    ) payload.put("category", cat);
    if (SPLIT_CUE.matcher(text).find()) {
      String mode = exp.path("splitMode").asText("");
      if (("personal".equals(mode) || "equal".equals(mode)) &&
        (!payload.hasNonNull("splitMode") || payload.path("splitMode").asText("").isBlank())) {
        payload.put("splitMode", mode);
      }
      String currentMode = payload.path("splitMode").asText("");
      if ("personal".equals(currentMode)) {
        if (payload.path("splitCount").asInt() < 1) payload.put("splitCount", 1);
      } else if ("equal".equals(currentMode) && PEOPLE_CUE.matcher(text).find() && payload.path("splitCount").asInt() < 1) {
        int n = exp.path("splitCount").asInt(0);
        if (n >= 1 && n <= 50) payload.put("splitCount", n);
      }
    }
    if (!payload.hasNonNull("note") || payload.path("note").asText("").isBlank()) {
      String note = exp.path("note").asText("").trim();
      if (!note.isEmpty()) payload.put("note", note.length() > 300 ? note.substring(0, 300) : note);
    }
  }

  private static String unitCurrency(String unit) {
    if (any(unit, "美元", "USD", "$")) return "USD";
    if (any(unit, "欧元", "EUR", "€")) return "EUR";
    if (any(unit, "日元", "JPY")) return "JPY";
    if (any(unit, "港币", "HKD")) return "HKD";
    return "CNY";
  }

  private static String currencyCue(String t) {
    if (any(t, "美元", "USD", "$", "美金")) return "USD";
    if (any(t, "欧元", "EUR", "€")) return "EUR";
    if (any(t, "日元", "JPY")) return "JPY";
    if (any(t, "港币", "HKD")) return "HKD";
    if (any(t, "人民币", "元", "块", "RMB", "CNY", "¥", "￥")) return "CNY";
    return null;
  }

  private static String categoryCue(String t) {
    if (any(t, "打车", "出租车", "滴滴", "公交", "地铁", "高铁", "火车", "机票", "车费", "加油", "停车", "过路费", "船票", "交通")) return "transport";
    if (any(t, "酒店", "住宿", "民宿", "宾馆", "客栈", "房费", "青旅")) return "lodging";
    if (any(t, "餐饮", "吃饭", "午饭", "晚饭", "早饭", "早餐", "午餐", "晚餐", "咖啡", "奶茶", "火锅", "小吃", "餐费", "聚餐")) return "food";
    if (any(t, "门票", "景点", "景区", "体验", "演出", "博物馆", "游船")) return "ticket";
    if (any(t, "消费", "花费", "花了", "买了", "购物", "纪念品")) return "other";
    return null;
  }

  private static int chineseNumber(String s) {
    if (s.matches("\\d+")) return Integer.parseInt(s);
    String digits = "一二三四五六七八九";
    if (s.equals("十")) return 10;
    if (s.equals("两") || s.equals("二")) return 2;
    if (s.length() == 1 && digits.contains(s)) return digits.indexOf(s) + 1;
    if (s.startsWith("十") && s.length() == 2) return 10 + digits.indexOf(s.charAt(1)) + 1;
    return -1;
  }

  private static Integer peopleCount(String t) {
    Matcher m = PEOPLE.matcher(t);
    while (m.find()) {
      int n = chineseNumber(m.group(1));
      if (n > 0) return n;
    }
    if (any(t, "我俩", "咱俩", "我们俩", "咱俩", "两个人", "二人", "情侣")) return 2;
    return null;
  }

  /**
   * Parse a Chinese expense sentence. With defaults=true this is the first message
   * (time defaults to now, category to other); with false only explicitly mentioned
   * fields are returned (used for supplements).
   */
  private ObjectNode parseExpense(String text, boolean defaults) {
    ObjectNode out = obj();
    Matcher m = AMOUNT.matcher(text);
    if (m.find()) {
      try {
        BigDecimal yuan = new BigDecimal(m.group(1));
        long minor = yuan.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
        if (minor > 0 && minor <= Integer.MAX_VALUE) out.put("amountMinor", (int) minor);
      } catch (Exception ignored) {}
      out.put("currency", unitCurrency(m.group(2)));
    } else {
      Matcher n = NUM.matcher(text.replaceAll("\\d{4}-\\d{2}-\\d{2}", " "));
      if (n.find()) {
        try {
          long minor = new BigDecimal(n.group(1)).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact();
          if (minor > 0 && minor <= Integer.MAX_VALUE) out.put("amountMinor", (int) minor);
        } catch (Exception ignored) {}
      }
      String cur = currencyCue(text);
      if (cur != null) out.put("currency", cur);
    }
    if (!out.has("currency")) {
      String cur = currencyCue(text);
      if (cur != null) out.put("currency", cur);
    }
    if (defaults) {
      String cat = categoryCue(text);
      out.put("category", cat == null ? "other" : cat);
      boolean vague = any(text, "上周", "上个月", "那天", "上次", "之前", "前几天", "改天", "不确定");
      if (!vague) {
        if (text.contains("昨天")) out.put("occurredAt", now() - 86400);
        else if (text.contains("前天")) out.put("occurredAt", now() - 2 * 86400);
        else out.put("occurredAt", now());
      }
      String note = text.length() > 300 ? text.substring(0, 300) : text;
      out.put("note", note);
    } else {
      String cat = categoryCue(text);
      if (cat != null) out.put("category", cat);
      Matcher d = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})").matcher(text);
      if (d.find()) {
        try {
          LocalDate day = LocalDate.parse(d.group(1));
          out.put("occurredAt", day.atTime(12, 0).atZone(ZONE).toEpochSecond());
        } catch (Exception ignored) {}
      } else if (any(text, "今天", "刚才", "现在", "刚刚")) out.put("occurredAt", now());
      else if (text.contains("昨天")) out.put("occurredAt", now() - 86400);
      else if (text.contains("前天")) out.put("occurredAt", now() - 2 * 86400);
    }
    boolean eq = any(text, "均摊", "AA", "aa", "平摊", "平分", "对半", "一起分", "分摊", "一起承担");
    boolean personal = any(text, "我个人", "我自己", "个人承担", "自己付", "各自", "我自己付", "我付的", "单独付", "自己承担", "个人");
    if (eq) {
      out.put("splitMode", "equal");
      Integer n = peopleCount(text);
      if (n != null) out.put("splitCount", n);
    } else if (personal) {
      out.put("splitMode", "personal");
      out.put("splitCount", 1);
    }
    return out;
  }

  private static List<String> missingFields(ObjectNode p) {
    List<String> miss = new ArrayList<>();
    if (!p.has("amountMinor") || p.path("amountMinor").asInt() <= 0) miss.add("amountMinor");
    if (!p.has("currency") || p.path("currency").asText("").isBlank()) miss.add("currency");
    if (!p.has("occurredAt")) miss.add("occurredAt");
    String mode = p.path("splitMode").asText("");
    if (!"equal".equals(mode) && !"personal".equals(mode)) miss.add("splitMode");
    else if ("equal".equals(mode) && p.path("splitCount").asInt() < 1) miss.add("splitCount");
    return miss;
  }

  private static String amountText(ObjectNode p) {
    if (!p.has("amountMinor")) return "";
    String s = BigDecimal.valueOf(p.path("amountMinor").asLong(), 2).stripTrailingZeros().toPlainString();
    return s + " " + p.path("currency").asText("CNY");
  }

  private static String categoryText(ObjectNode p) {
    String note = p.path("note").asText("");
    if (any(note, "打车", "出租车", "滴滴")) return "打车费";
    return switch (p.path("category").asText("other")) {
      case "transport" -> "交通费";
      case "lodging" -> "住宿费";
      case "food" -> "餐饮费";
      case "ticket" -> "门票费";
      default -> "消费";
    };
  }

  private static String followUp(ObjectNode p, List<String> missing) {
    String first = missing.get(0);
    String amount = amountText(p);
    String what = amount.isEmpty() ? "这笔消费" : "这笔" + amount + "的" + categoryText(p);
    return switch (first) {
      case "amountMinor" -> "这笔消费是多少钱？";
      case "currency" -> "这笔消费是用什么币种支付的？";
      case "occurredAt" -> "这笔消费是什么时候发生的？";
      case "splitMode" -> what + "由几人分摊，还是你个人承担？";
      case "splitCount" -> what + "由几人分摊？";
      default -> "请补充：" + String.join("、", missing);
    };
  }

  // ------------------------------------------------------------------ A-group existing helpers

  public Object history() {
    c.get("trip", trip);
    return page(c.list("message", trip, true), true);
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
