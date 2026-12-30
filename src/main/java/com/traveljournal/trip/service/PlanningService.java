package com.traveljournal.trip.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import com.traveljournal.map.service.Geo;
import com.traveljournal.map.service.MapService;
import java.time.LocalDate;
import java.util.*;

/** B2 planning workflow (6.1 / 6.3), destination ideas (15.5) and async plan jobs. */
public class PlanningService extends Base {

  private static final String[] DAY_TITLES = { "初见", "漫步", "寻味", "登高", "慢游", "探秘", "闲逛", "拾光" };

  public PlanningService(Data c) {
    super(c);
  }

  // ------------------------------------------------------------------ 6.1 start plan
  public Object startPlan() {
    var tripRow = c.get("trip", trip);
    check(tripRow.path("version").asInt() == Integer.parseInt(s("version")), 52002);
    check(tripRow.path("planVersion").asInt() == 0, 52006);
    check(activePlanTask(tripRow) == null, 52003);
    var input = obj("version", b.path("version").asInt(), "mode", s("mode"));
    var task = enqueue("plan", trip, (ObjectNode) input);
    tripRow.put("activeTaskId", task.path("taskId").asText());
    c.put("trip", trip, trip, tripRow);
    return taskAck(task);
  }

  // ------------------------------------------------------------------ 6.3 replan
  public Object replan() {
    var tripRow = c.get("trip", trip);
    check(tripRow.path("version").asInt() == Integer.parseInt(s("version")), 52002);
    check(tripRow.path("planVersion").asInt() >= 1 && c.find("plan", trip) != null, 52006);
    check(tripRow.path("planVersion").asInt() == Integer.parseInt(s("planVersion")), 52002);
    check(activePlanTask(tripRow) == null, 52003);
    var oldPlan = c.get("plan", trip);
    var requirement = b.get("requirements");
    var effective = tripRow.deepCopy();
    if (requirement != null && requirement.isObject()) applyRequirements(effective, (ObjectNode) requirement);
    if (b.hasNonNull("schedule")) validateSchedule(effective, oldPlan, (ArrayNode) b.get("schedule"));
    var input = obj("version", b.path("version").asInt(), "planVersion", b.path("planVersion").asInt(), "mode", s("mode"));
    if (requirement != null && requirement.isObject()) input.set("requirements", requirement);
    if (b.hasNonNull("schedule")) input.set("schedule", b.get("schedule"));
    var task = enqueue("replan", trip, input);
    tripRow.put("activeTaskId", task.path("taskId").asText());
    c.put("trip", trip, trip, tripRow);
    return taskAck(task);
  }

  private String activePlanTask(ObjectNode tripRow) {
    String active = tripRow.path("activeTaskId").asText("");
    if (!active.isEmpty()) {
      var t = c.find("task", active);
      if (t != null && Set.of("queued", "running").contains(t.path("status").asText())) return active;
    }
    for (var t : c.list("task", trip)) {
      if (Set.of("plan", "replan").contains(t.path("taskType").asText()) && Set.of("queued", "running").contains(t.path("status").asText())) {
        return t.path("taskId").asText();
      }
    }
    return null;
  }

  // ------------------------------------------------------------------ background execution
  public void process(String taskId) {
    var t = c.get("task", taskId);
    if (!"queued".equals(t.path("status").asText())) return;
    String type = t.path("taskType").asText();
    var input = (ObjectNode) t.path("input");
    String tripId = t.path("tripId").asText();
    var tripRow = c.get("trip", tripId);
    try {
      check(tripRow.path("version").asInt() == input.path("version").asInt(), 52002);
      if ("replan".equals(type)) check(tripRow.path("planVersion").asInt() == input.path("planVersion").asInt(), 52002);
      var oldPlan = c.find("plan", tripId);
      String planId = oldPlan == null ? "plan_" + id().substring(0, 12) : oldPlan.path("planId").asText();
      int newVersion = oldPlan == null ? 1 : tripRow.path("planVersion").asInt() + 1;
      var effective = tripRow.deepCopy();
      if (input.has("requirements")) applyRequirements(effective, (ObjectNode) input.get("requirements"));
      String mode = input.path("mode").asText("walk");
      // 高德检索/路线与景点缓存写入都在账号锁之外完成（期间缓存按单条 upsert，互不覆盖）。
      var plan = composePlan(effective, mode, planId, newVersion, oldPlan,
        "replan".equals(type) && input.has("schedule") ? (ArrayNode) input.get("schedule") : null);
      long ts = now();
      plan.put("updatedAt", ts);
      // 新行程完整生成后，才用短事务重读并一次性提交 plan / trip / task。
      AccountTx.call(c.user, () -> {
        var task = c.find("task", taskId);
        if (task == null || !"queued".equals(task.path("status").asText())) return null; // 任务已取消：丢弃本次结果
        var freshTrip = c.get("trip", tripId);
        check(freshTrip.path("version").asInt() == input.path("version").asInt(), 52002);
        if ("replan".equals(type)) check(freshTrip.path("planVersion").asInt() == input.path("planVersion").asInt(), 52002);
        c.put("plan", tripId, tripId, plan);
        if (input.has("requirements")) copyRequirementFields(effective, freshTrip);
        freshTrip.put("version", freshTrip.path("version").asInt() + 1);
        freshTrip.put("planVersion", newVersion);
        freshTrip.put("updatedAt", ts);
        freshTrip.putNull("activeTaskId");
        c.put("trip", tripId, tripId, freshTrip);
        task.set("result", obj("planResult", plan));
        task.put("status", "succeeded").put("progress", 100).putNull("errorCode").putNull("errorMessage").putNull("retryAfterSec").put("updatedAt", ts);
        c.put("task", taskId, tripId, task);
        return null;
      });
    } catch (Fault f) {
      fail(taskId, tripId, f.code, faultMessage(f.code));
    } catch (Exception e) {
      org.slf4j.LoggerFactory.getLogger(PlanningService.class).warn("planning job failed", e);
      fail(taskId, tripId, 52005, "规划流程失败");
    }
  }

  private String faultMessage(int code) {
    return switch (code) {
      case 52001 -> "旅行不存在";
      case 52002 -> "旅行或行程版本过期";
      case 52003 -> "该旅行已有规划任务运行";
      case 52004 -> "行程节点、天数或约束不合法";
      case 52005 -> "规划流程失败";
      case 52006 -> "旅行状态不允许此操作";
      case 51001 -> "景点不存在";
      case 51002 -> "高德接口限流，请稍后重试";
      case 51003, 51004 -> "高德请求失败或结果异常";
      default -> "规划流程失败";
    };
  }

  private void fail(String taskId, String tripId, int code, String message) {
    try {
      AccountTx.run(c.user, () -> {
        var t = c.find("task", taskId);
        // 已取消或已结束的任务不再改写；只把仍在排队的本次任务标为失败
        if (t == null || !"queued".equals(t.path("status").asText())) return;
        long ts = now();
        t.put("status", "failed").put("progress", 0).put("errorCode", code).put("errorMessage", message);
        t.putNull("retryAfterSec");
        t.putNull("result");
        t.put("updatedAt", ts);
        c.put("task", taskId, tripId, t);
        var tripRow = c.find("trip", tripId);
        if (tripRow != null && taskId.equals(tripRow.path("activeTaskId").asText())) {
          tripRow.putNull("activeTaskId");
          tripRow.put("updatedAt", ts);
          c.put("trip", tripId, tripId, tripRow);
        }
      });
    } catch (Exception e) {
      org.slf4j.LoggerFactory.getLogger(PlanningService.class).warn("无法记录规划任务失败状态 {}", taskId, e);
    }
  }

  // ------------------------------------------------------------------ requirement / schedule validation
  private void applyRequirements(ObjectNode tripRow, ObjectNode req) {
    String dest = req.path("destination").asText(tripRow.path("destination").asText());
    check(dest.equals(tripRow.path("destination").asText()), 52004);
    int days = req.path("days").asInt(0);
    check(days >= 1 && days <= 30, 52004);
    tripRow.put("days", days);
    if (req.has("preferences") && req.get("preferences").isArray()) tripRow.set("preferences", req.get("preferences"));
    else tripRow.set("preferences", JSON.createArrayNode());
    tripRow.put("travelers", req.path("travelers").asInt(1));
    JsonNode sd = req.get("startDate");
    String date = sd == null || sd.isNull() ? null : sd.asText();
    if (date != null) {
      try { LocalDate.parse(date); } catch (Exception e) { throw new Fault(52004); }
    }
    tripRow.put("startDate", date);
    tripRow.put("endDate", date == null ? null : LocalDate.parse(date).plusDays(days - 1).toString());
  }

  private void copyRequirementFields(ObjectNode from, ObjectNode to) {
    for (String k : List.of("days", "preferences", "travelers", "startDate", "endDate")) if (from.has(k)) to.set(k, from.get(k));
  }

  private void validateSchedule(ObjectNode tripRow, ObjectNode oldPlan, ArrayNode schedule) {
    int days = tripRow.path("days").asInt();
    check(schedule.size() == days && days >= 1 && days <= 30, 52004);
    var seenDays = new HashSet<Integer>();
    var oldStops = existingStops(oldPlan);
    for (var d : schedule) {
      int day = d.path("day").asInt();
      check(day >= 1 && day <= days && seenDays.add(day), 52004);
      check(d.path("theme").asText("").length() >= 1, 52004);
      var seenStops = new HashSet<String>();
      for (var st : d.path("stops")) {
        int stay = st.path("stayMin").asInt();
        check(stay >= 1 && stay <= 1440, 52004);
        check(!st.path("activity").asText("").isBlank() && !st.path("poiId").asText("").isBlank(), 52004);
        String sid = st.path("stopId").asText("");
        if (!sid.isEmpty()) {
          check(oldStops.containsKey(sid) && seenStops.add(sid), 52004);
        }
      }
    }
  }

  private Map<String, ObjectNode> existingStops(ObjectNode oldPlan) {
    var out = new HashMap<String, ObjectNode>();
    if (oldPlan == null) return out;
    for (var d : oldPlan.path("days")) for (var st : d.path("stops")) out.put(st.path("stopId").asText(), (ObjectNode) st);
    return out;
  }

  // ------------------------------------------------------------------ plan composition
  private ObjectNode composePlan(ObjectNode tripRow, String mode, String planId, int newVersion, ObjectNode oldPlan, ArrayNode schedule) {
    String tripId = tripRow.path("tripId").asText();
    int totalDays = tripRow.path("days").asInt();
    var days = JSON.createArrayNode();
    LocalDate start = null;
    String sd = tripRow.path("startDate").asText(null);
    if (sd != null && !sd.isBlank() && !"null".equals(sd)) start = LocalDate.parse(sd);
    if (schedule != null) {
      var oldStops = existingStops(oldPlan);
      var byDay = new TreeMap<Integer, JsonNode>();
      for (var d : schedule) byDay.put(d.path("day").asInt(), d);
      var usedStopIds = new HashSet<String>();
      for (int day = 1; day <= totalDays; day++) {
        var edit = (ObjectNode) byDay.get(day);
        var stops = JSON.createArrayNode();
        for (var es : edit.path("stops")) {
          String sid = es.path("stopId").asText("");
          String poiId = es.path("poiId").asText();
          var old = sid.isEmpty() ? null : oldStops.get(sid);
          ObjectNode stop;
          if (old != null && old.path("poi").path("poiId").asText().equals(poiId) && usedStopIds.add(sid)) {
            stop = old.deepCopy();
            stop.put("activity", es.path("activity").asText()).put("stayMin", es.path("stayMin").asInt());
          } else {
            var poi = resolvePoi(tripRow, poiId);
            String newId = "st_" + id().substring(0, 12);
            while (usedStopIds.contains(newId)) newId = "st_" + id().substring(0, 12);
            usedStopIds.add(newId);
            stop = obj("stopId", newId, "poi", poi, "activity", es.path("activity").asText(), "stayMin", es.path("stayMin").asInt());
          }
          stops.add(stop);
        }
        days.add(buildDay(day, start, edit.path("theme").asText(), stops, mode));
      }
    } else if (oldPlan != null && oldPlan.path("days").size() == totalDays) {
      // structure unchanged: keep themes and stops, recompute all adjacent route segments
      for (var oldDay : oldPlan.path("days")) {
        days.add(buildDay(oldDay.path("day").asInt(), start, oldDay.path("theme").asText(), (ArrayNode) oldDay.path("stops").deepCopy(), mode));
      }
    } else {
      var pois = new MapService(c).planningPois(tripRow.path("destination").asText());
      for (var poi : pois) c.put("poi", poi.path("poiId").asText(), "", poi);
      String pref = tripRow.path("preferences").size() > 0 ? tripRow.path("preferences").get(0).asText() : "自在";
      int cursor = 0;
      for (int day = 1; day <= totalDays; day++) {
        int count = day % 2 == 1 ? 3 : 2;
        var stops = JSON.createArrayNode();
        for (int i = 0; i < count; i++) {
          var poi = pois.get(cursor++ % pois.size());
          String stopId = "st_" + id().substring(0, 12);
          stops.add(obj(
            "stopId", stopId, "poi", poi,
            "activity", pref + "·" + poi.path("name").asText(),
            "stayMin", 90 + (i % 3) * 30
          ));
        }
        String theme = pref + " · " + DAY_TITLES[(day - 1) % DAY_TITLES.length];
        days.add(buildDay(day, start, theme, stops, mode));
      }
    }
    return obj("planId", planId, "planVersion", newVersion, "mode", mode, "days", days, "updatedAt", now());
  }

  private ObjectNode buildDay(int day, LocalDate start, String theme, ArrayNode stops, String mode) {
    var segments = JSON.createArrayNode();
    var mp = new MapService(c);
    for (int i = 1; i < stops.size(); i++) {
      var from = (ObjectNode) stops.get(i - 1).path("poi");
      var to = (ObjectNode) stops.get(i).path("poi");
      var r = mp.route(from, to, mode);
      var seg = obj("fromPoiId", from.path("poiId").asText(), "toPoiId", to.path("poiId").asText(), "mode", mode);
      seg.setAll(r);
      segments.add(seg);
    }
    return obj(
      "day", day, "date", start == null ? null : start.plusDays(day - 1).toString(),
      "theme", theme, "stops", stops, "segments", segments
    );
  }

  private ObjectNode resolvePoi(ObjectNode tripRow, String poiId) {
    var found = c.find("poi", poiId);
    if (found != null) return found;
    var mp = new MapService(c);
    for (var p : mp.planningPois(tripRow.path("destination").asText())) if (p.path("poiId").asText().equals(poiId)) { c.put("poi", poiId, "", p); return p; }
    if (!mp.amapReadyForPlanning()) {
      for (var p : Geo.allBuiltin()) if (p.path("poiId").asText().equals(poiId)) { c.put("poi", poiId, "", p); return p; }
      for (var p : Geo.planningPois(tripRow.path("destination").asText())) if (p.path("poiId").asText().equals(poiId)) { c.put("poi", poiId, "", p); return p; }
    }
    throw new Fault(51001);
  }

  // ------------------------------------------------------------------ 15.5 destination recommendations
  private static final String[][] DEST = {
    { "大理", "300", "古城,慢游,自然,文艺,洱海" },
    { "成都", "280", "美食,慢游,熊猫,休闲,古镇" },
    { "厦门", "330", "海边,海岛,文艺,慢游,美食" },
    { "三亚", "600", "海边,海岛,亲子,度假,舒适" },
    { "西安", "260", "历史,人文,美食,古城,博物馆" },
    { "杭州", "320", "自然,山水,慢游,人文,古镇" },
    { "桂林", "280", "山水,自然,摄影,慢游" },
    { "北京", "380", "历史,人文,博物馆,古城,亲子" },
    { "上海", "450", "都市,文艺,购物,夜景,亲子" },
    { "重庆", "260", "美食,夜景,都市,文艺" },
    { "长沙", "240", "美食,都市,文艺,夜生活" },
    { "南京", "270", "历史,人文,博物馆,古城" },
    { "苏州", "300", "古城,古镇,人文,文艺,慢游" },
    { "丽江", "300", "古城,慢游,自然,文艺,摄影" },
    { "青岛", "320", "海边,海岛,美食,文艺,慢游" },
    { "广州", "320", "美食,都市,亲子,历史" },
    { "武汉", "250", "美食,人文,都市,历史,亲子" },
    { "泉州", "240", "古城,人文,美食,慢游" },
    { "拉萨", "400", "人文,自然,摄影,徒步" },
    { "哈尔滨", "300", "冰雪,都市,建筑,美食" },
    { "昆明", "260", "自然,慢游,美食,亲子" },
    { "敦煌", "350", "自然,历史,摄影,徒步" }
  };

  private static final String[] KNOWN_TAGS = { "慢游", "古城", "古镇", "美食", "自然", "山水", "亲子", "摄影", "海边", "海岛", "人文", "历史", "徒步", "文艺", "休闲", "舒适", "博物馆", "夜景", "购物", "都市", "度假", "冰雪", "度假", "夜景" };

  public Object recommend() {
    String description = s("description");
    check(description.length() >= 1 && description.length() <= 500, 10001);
    Integer parsedDays = null;
    var mDays = java.util.regex.Pattern.compile("(\\d{1,2})\\s*(?:天|日)").matcher(description);
    if (mDays.find()) {
      int d = Integer.parseInt(mDays.group(1));
      if (d >= 1 && d <= 30) parsedDays = d;
    }
    Long parsedBudget = null;
    var mBudget = java.util.regex.Pattern.compile("(?:预算|花费|人均)?\\s*(\\d+(?:\\.\\d+)?)\\s*(万|千|[kK]|元|块)").matcher(description);
    if (mBudget.find()) {
      double n = Double.parseDouble(mBudget.group(1));
      String unit = mBudget.group(2);
      double yuan = switch (unit) {
        case "万" -> n * 10000;
        case "千", "k", "K" -> n * 1000;
        default -> n;
      };
      parsedBudget = Math.round(yuan * 100);
    }
    var parsedPrefs = new ArrayList<String>();
    for (String tag : KNOWN_TAGS) if (description.contains(tag) && !parsedPrefs.contains(tag)) parsedPrefs.add(tag);
    if (parsedPrefs.isEmpty()) {
      if (description.contains("躺平") || description.contains("放松") || description.contains("度假")) parsedPrefs.add("慢游");
      if (description.contains("吃")) parsedPrefs.add("美食");
      if (description.contains("拍照") || description.contains("出片")) parsedPrefs.add("摄影");
      if (description.contains("海")) parsedPrefs.add("海边");
      if (description.contains("古")) parsedPrefs.add("古城");
    }
    var parsed = obj("description", description);
    int reqDays = b.hasNonNull("days") ? b.path("days").asInt() : (parsedDays == null ? 0 : parsedDays);
    if (reqDays > 0) parsed.put("days", reqDays);
    Long reqBudget = b.hasNonNull("budgetMinor") ? b.path("budgetMinor").asLong() : parsedBudget;
    if (reqBudget != null) parsed.put("budgetMinor", reqBudget);
    ArrayNode reqPrefs = b.has("preferences") && b.get("preferences").isArray() ? (ArrayNode) b.get("preferences") : null;
    ArrayNode prefsOut = JSON.createArrayNode();
    if (reqPrefs != null && !reqPrefs.isEmpty()) for (var p : reqPrefs) prefsOut.add(p.asText());
    else for (var p : parsedPrefs) prefsOut.add(p);
    parsed.set("preferences", prefsOut);
    var excluded = new LinkedHashSet<String>();
    if (b.has("exclude") && b.get("exclude").isArray()) for (var e : b.get("exclude")) excluded.add(e.asText());
    parsed.set("exclude", JSON.valueToTree(new ArrayList<>(excluded)));
    int days = reqDays > 0 ? reqDays : 4;
    var activePrefs = new ArrayList<String>();
    for (var p : prefsOut) activePrefs.add(p.asText());
    var candidates = new ArrayList<ObjectNode>();
    for (var d : DEST) {
      String name = d[0];
      if (excluded.contains(name)) continue;
      int perDay = Integer.parseInt(d[1]);
      String[] tags = d[2].split(",");
      int overlap = 0;
      var matchedTags = JSON.createArrayNode();
      for (String tag : tags) if (activePrefs.contains(tag)) { overlap++; matchedTags.add(tag); }
      if (matchedTags.isEmpty()) for (int i = 0; i < Math.min(2, tags.length); i++) matchedTags.add(tags[i]);
      long estimateMinor = (long) perDay * days * 100L;
      int score = 52 + overlap * 14 + Math.floorMod((name + description).hashCode(), 9);
      String budgetNote = "";
      if (reqBudget != null && reqBudget > 0) {
        if (estimateMinor <= reqBudget) { score += 14; budgetNote = "，预估人均约 ¥" + (estimateMinor / 100) + "，在你的预算内"; }
        else {
          double over = (double) (estimateMinor - reqBudget) / reqBudget;
          score -= (int) Math.min(24, Math.round(over * 30));
          budgetNote = "，预估人均约 ¥" + (estimateMinor / 100) + "，略高于预算，可以压缩住宿和交通";
        }
      } else {
        budgetNote = "，预估人均约 ¥" + (estimateMinor / 100);
      }
      score = Math.max(0, Math.min(100, score));
      String reason;
      if (overlap > 0) {
        var parts = new ArrayList<String>();
        for (String t : activePrefs) if (d[2].contains(t)) parts.add(t);
        reason = "你偏好" + String.join("、", parts) + "，" + name + "的" + tags[0] + "与" + tags[1] + "很对味" + budgetNote + "。";
      } else {
        reason = name + "以" + tags[0] + "和" + tags[1] + "见长，适合" + days + "天的轻松行程" + budgetNote + "。";
      }
      candidates.add(obj(
        "destination", name, "match", score, "days", days,
        "perPersonMinor", estimateMinor, "tags", matchedTags, "reason", reason
      ));
    }
    candidates.sort(Comparator.comparingInt((ObjectNode n) -> -n.path("match").asInt()).thenComparing(n -> n.path("destination").asText()));
    var list = JSON.createArrayNode();
    for (int i = 0; i < Math.min(4, candidates.size()); i++) list.add(candidates.get(i));
    return obj("parsed", parsed, "list", list);
  }

}
