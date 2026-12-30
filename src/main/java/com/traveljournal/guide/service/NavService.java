package com.traveljournal.guide.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import com.traveljournal.map.service.Geo;
import com.traveljournal.map.service.MapService;
import java.util.*;

/** B5 navigation: preview, session, deviations and decisions (AMap Web Service, local fallback without a key). */
public class NavService extends Base {

  private static final List<String> MODES = List.of("walk", "drive", "transit", "cycle");
  private static final String NAV_VIEW =
    "navId tripId planVersion status nextStop mode polyline distanceM durationSec trafficLights traffic steps alternatives provider version";

  public NavService(Data c) {
    super(c);
  }

  private static String modeLabel(String mode) {
    return switch (mode == null ? "walk" : mode) {
      case "drive" -> "驾车";
      case "transit" -> "公交";
      case "cycle" -> "骑行";
      default -> "步行";
    };
  }

  private ObjectNode fromWrapper(JsonNode point) {
    return obj("location", point.deepCopy());
  }

  /** 20.1 preview only, nothing is persisted. */
  public Object previewNav() {
    c.get("trip", trip);
    var plan = requirePlan(Integer.parseInt(s("planVersion")));
    var stop = findStop(plan, s("nextStopId"));
    ObjectNode from = (ObjectNode) b.get("from");
    String mode = s("mode");
    var route = new MapService(c).routeDetail(fromWrapper(from), (ObjectNode) stop.get("poi"), mode);
    var out = obj(
      "nextStop", stop.deepCopy(),
      "mode", mode,
      "polyline", route.get("polyline"),
      "distanceM", route.path("distanceM").asInt(),
      "durationSec", route.path("durationSec").asInt(),
      "trafficLights", route.get("trafficLights"),
      "traffic", route.get("traffic"),
      "steps", route.get("steps"),
      "alternatives", alternatives(from, stop, mode),
      "provider", route.path("provider").asText("amap")
    );
    return out;
  }

  /** 20.2 start a navigation session. */
  public Object startNav() {
    var tripRow = c.get("trip", trip);
    check(profile().at("/profile/trackConsent").asBoolean(), 63001);
    var plan = requirePlan(Integer.parseInt(s("planVersion")));
    var stop = findStop(plan, s("nextStopId"));
    String mode = s("mode");
    ObjectNode from = (ObjectNode) b.get("from");
    var route = new MapService(c).routeDetail(fromWrapper(from), (ObjectNode) stop.get("poi"), mode);
    long ts = now();
    String navId = "nav_" + id().substring(0, 16);
    var nav = obj(
      "navId", navId,
      "tripId", trip,
      "planVersion", plan.path("planVersion").asInt(),
      "status", "active",
      "nextStop", stop.deepCopy(),
      "nextStopId", stop.path("stopId").asText(),
      "mode", mode,
      "from", from.deepCopy(),
      "polyline", route.get("polyline"),
      "distanceM", route.path("distanceM").asInt(),
      "durationSec", route.path("durationSec").asInt(),
      "trafficLights", route.get("trafficLights"),
      "traffic", route.get("traffic"),
      "steps", route.get("steps"),
      "alternatives", alternatives(from, stop, mode),
      "provider", route.path("provider").asText("amap"),
      "version", 1,
      "deviations", JSON.createArrayNode(),
      "createdAt", ts,
      "updatedAt", ts
    );
    c.put("nav", navId, trip, nav);
    return view(nav);
  }

  /** 20.3 read current navigation; refreshes estimate with the current mode. */
  public Object readNav() {
    var nav = c.find("nav", p("navId"));
    check(nav != null, 63002);
    String tId = nav.path("tripId").asText();
    checkCurrent(nav, tId);
    if (!"ended".equals(nav.path("status").asText())) {
      refresh(nav);
      c.put("nav", p("navId"), tId, nav);
    }
    return view(nav);
  }

  /** 20.4 report an off-route point, return nearest route point and on-the-way suggestions. */
  public Object offroute() {
    var nav = c.find("nav", p("navId"));
    check(nav != null, 63002);
    String tId = nav.path("tripId").asText();
    checkCurrent(nav, tId);
    check(!"ended".equals(nav.path("status").asText()), 63002);
    check(profile().at("/profile/trackConsent").asBoolean(), 63001);
    ObjectNode point = (ObjectNode) b.get("point");
    long sampledAt = b.path("sampledAt").asLong();
    double accuracyM = b.path("accuracyM").asDouble();
    var deviations = (ArrayNode) nav.withArray("deviations");
    for (var existing : deviations) {
      boolean open = "open".equals(existing.path("status").asText());
      if (!open) continue;
      long diff = Math.abs(existing.path("sampledAt").asLong() - sampledAt);
      double moved = Geo.distance(existing.path("point"), point);
      if (diff <= 60 || moved <= 30) {
        var out = obj(
          "deviationId", existing.path("deviationId").asText(),
          "distanceM", existing.path("distanceM").asInt(),
          "nearest", existing.path("nearest"),
          "lateSec", existing.path("lateSec").asInt(),
          "choices", existing.path("choices")
        );
        return out;
      }
    }
    JsonNode polyline = nav.path("polyline");
    var nearest = nearestOnLine(point, polyline);
    int distanceM = (int) Math.round(Geo.distance(point, nearest));
    String mode = nav.path("mode").asText("walk");
    var stop = nav.path("nextStop");
    int lateSec = 0;
    try {
      var route = new MapService(c).route(fromWrapper(point), (ObjectNode) stop.get("poi"), mode);
      lateSec = Math.max(0, route.path("durationSec").asInt() - nav.path("durationSec").asInt());
    } catch (Fault f) {
      lateSec = Math.max(0, nav.path("durationSec").asInt());
    }
    var choices = new ArrayNode(JSON.getNodeFactory());
    String nextPoiId = stop.path("poi").path("poiId").asText("");
    var candidates = new ArrayList<Object[]>();
    var nearby = new MapService(c).nearbyRaw(point, 1500, 15);
    for (var poi : nearby) {
      if (poi.path("poiId").asText().equals(nextPoiId)) continue;
      double d = poi.path("distanceM").asDouble(Geo.distance(point, poi.path("location")));
      if (d <= 1500) candidates.add(new Object[] { d, poi });
    }
    candidates.sort(Comparator.comparingDouble(a -> (Double) a[0]));
    for (var cand : candidates) {
      if (choices.size() >= 5) break;
      var poi = (ObjectNode) cand[1];
      int eta;
      try {
        var r = new MapService(c).route(fromWrapper(point), poi, mode);
        eta = r.path("durationSec").asInt();
      } catch (Fault f) {
        continue;
      }
      var entry = obj("poi", poi.deepCopy(), "distanceM", (int) Math.round((Double) cand[0]), "etaSec", eta, "rating", null, "stayMin", 20);
      choices.add(entry);
    }
    String deviationId = "dev_" + id().substring(0, 16);
    var dev = obj(
      "deviationId", deviationId,
      "point", point.deepCopy(),
      "sampledAt", sampledAt,
      "accuracyM", accuracyM,
      "distanceM", distanceM,
      "nearest", nearest,
      "lateSec", lateSec,
      "choices", choices,
      "status", "open",
      "createdAt", now()
    );
    deviations.add(dev);
    nav.put("status", "deviated").put("updatedAt", now());
    c.put("nav", p("navId"), tId, nav);
    return obj(
      "deviationId", deviationId,
      "distanceM", distanceM,
      "nearest", nearest.deepCopy(),
      "lateSec", lateSec,
      "choices", choices.deepCopy()
    );
  }

  /** 20.5 correct / add / ignore / switch / next / end. */
  public Object navDecision() {
    var nav = c.find("nav", p("navId"));
    check(nav != null, 63002);
    String tId = nav.path("tripId").asText();
    var tripRow = c.find("trip", tId);
    check(tripRow != null, 63002);
    String action = s("action");
    check(!"ended".equals(nav.path("status").asText()), 63002);
    check(b.path("version").asInt() == nav.path("version").asInt(), 63002);
    check(b.path("planVersion").asInt() == nav.path("planVersion").asInt(), 63002);
    var plan = c.find("plan", tId);
    check(plan != null && plan.path("planVersion").asInt() == nav.path("planVersion").asInt(), 63002);
    ObjectNode dev = null;
    if (Set.of("correct", "add", "ignore").contains(action)) {
      String devId = s("deviationId");
      check(!devId.isEmpty(), 10002);
      for (var d : nav.withArray("deviations")) if (devId.equals(d.path("deviationId").asText())) dev = (ObjectNode) d;
      check(dev != null, 63002);
    }
    long ts = now();
    switch (action) {
      case "ignore" -> {
        dev.put("status", "ignored").put("decidedAt", ts);
        nav.put("status", "active");
      }
      case "correct" -> {
        dev.put("status", "resolved").put("decidedAt", ts);
        ObjectNode from = b.hasNonNull("from") ? (ObjectNode) b.get("from") : (ObjectNode) dev.get("point");
        applyRoute(nav, from, (ObjectNode) nav.get("nextStop"), nav.path("mode").asText("walk"));
        nav.set("from", from.deepCopy());
        nav.put("status", "active");
      }
      case "switch" -> {
        String mode = s("mode");
        check(MODES.contains(mode), 10002);
        ObjectNode from = b.hasNonNull("from") ? (ObjectNode) b.get("from") : (ObjectNode) nav.get("from");
        nav.put("mode", mode);
        applyRoute(nav, from, (ObjectNode) nav.get("nextStop"), mode);
        nav.set("from", from.deepCopy());
        nav.put("status", "active");
      }
      case "next" -> {
        var all = allStops(plan);
        int idx = -1;
        for (int i = 0; i < all.size(); i++) if (all.get(i).path("stopId").asText().equals(nav.path("nextStopId").asText())) idx = i;
        check(idx >= 0, 63002);
        resolveOpen(nav, ts);
        if (idx + 1 >= all.size()) {
          nav.put("status", "ended");
        } else {
          ObjectNode target = all.get(idx + 1);
          ObjectNode from = (ObjectNode) ((ObjectNode) nav.get("nextStop")).get("poi").get("location");
          nav.set("from", from.deepCopy());
          nav.set("nextStop", target.deepCopy());
          nav.put("nextStopId", target.path("stopId").asText());
          applyRoute(nav, from, target, nav.path("mode").asText("walk"));
          nav.put("status", "active");
        }
      }
      case "end" -> {
        var devs = nav.withArray("deviations");
        for (var d : devs) if ("open".equals(d.path("status").asText())) ((ObjectNode) d).put("status", "ignored").put("decidedAt", ts);
        nav.put("status", "ended").put("endedAt", ts);
      }
      case "add" -> {
        String poiId = s("poiId");
        check(!poiId.isEmpty(), 10002);
        check("confirmed".equals(s("decision")), 10001);
        var poi = resolvePoi(tId, tripRow, poiId);
        ObjectNode from = b.hasNonNull("from") ? (ObjectNode) b.get("from")
          : dev.has("point") && dev.get("point").isObject() ? (ObjectNode) dev.get("point") : (ObjectNode) nav.get("from");
        // locate the current next stop in the plan; insert the new stop right before it.
        check(plan.has("days") && plan.get("days").isArray(), 63002);
        boolean inserted = false;
        ObjectNode dayNode = null;
        int stopIdx = -1;
        for (var day : plan.get("days")) {
          var stops = day.path("stops");
          for (int i = 0; i < stops.size(); i++) {
            if (stops.get(i).path("stopId").asText().equals(nav.path("nextStopId").asText())) {
              dayNode = (ObjectNode) day;
              stopIdx = i;
            }
          }
        }
        check(dayNode != null && stopIdx >= 0, 63002);
        String newStopId = "st_" + id().substring(0, 12);
        var newStop = obj("stopId", newStopId, "poi", poi, "activity", "顺路游览", "stayMin", 20);
        var stops = (ArrayNode) dayNode.get("stops");
        stops.insert(stopIdx, newStop);
        // rebuild this day's segments with the plan's travel mode
        String planMode = plan.path("mode").asText("walk");
        var segs = new ArrayNode(JSON.getNodeFactory());
        var ms = new MapService(c);
        for (int i = 0; i + 1 < stops.size(); i++) {
          var a = stops.get(i);
          var z = stops.get(i + 1);
          var r = ms.route((ObjectNode) a.get("poi"), (ObjectNode) z.get("poi"), planMode);
          var seg = obj("fromPoiId", a.path("poi").path("poiId").asText(), "toPoiId", z.path("poi").path("poiId").asText(), "mode", planMode);
          seg.setAll(r);
          segs.add(seg);
        }
        dayNode.set("segments", segs);
        int newPlanVersion = plan.path("planVersion").asInt() + 1;
        plan.put("planVersion", newPlanVersion).put("updatedAt", ts);
        tripRow.put("planVersion", newPlanVersion).put("version", tripRow.path("version").asInt() + 1).put("updatedAt", ts);
        // navigation route from the reported position to the newly added stop
        applyRoute(nav, from, newStop, nav.path("mode").asText("walk"));
        nav.set("from", from.deepCopy());
        nav.set("nextStop", newStop.deepCopy());
        nav.put("nextStopId", newStopId).put("planVersion", newPlanVersion);
        var devs = nav.withArray("deviations");
        for (var d : devs) if ("open".equals(d.path("status").asText())) ((ObjectNode) d).put("status", "resolved").put("decidedAt", ts);
        nav.put("status", "active");
        c.put("plan", tId, tId, plan);
        c.put("trip", tId, tId, tripRow);
        inserted = true;
        check(inserted, 63002);
      }
      default -> throw new Fault(10001);
    }
    nav.put("version", nav.path("version").asInt() + 1).put("updatedAt", ts);
    c.put("nav", p("navId"), tId, nav);
    return view(nav);
  }

  // ------------------------------------------------------------------ helpers
  private ObjectNode requirePlan(int requestedVersion) {
    var tripRow = c.get("trip", trip);
    var plan = c.find("plan", trip);
    check(
      plan != null &&
        tripRow.path("planVersion").asInt() == requestedVersion &&
        plan.path("planVersion").asInt() == requestedVersion,
      63002
    );
    return plan;
  }

  private void checkCurrent(ObjectNode nav, String tId) {
    var tripRow = c.find("trip", tId);
    var plan = c.find("plan", tId);
    check(
      tripRow != null &&
        plan != null &&
        tripRow.path("planVersion").asInt() == nav.path("planVersion").asInt() &&
        plan.path("planVersion").asInt() == nav.path("planVersion").asInt(),
      63002
    );
  }

  private ObjectNode findStop(ObjectNode plan, String stopId) {
    for (var day : plan.path("days")) {
      for (var stop : day.path("stops")) {
        if (stop.path("stopId").asText().equals(stopId)) return (ObjectNode) stop;
      }
    }
    throw new Fault(63002);
  }

  private List<ObjectNode> allStops(ObjectNode plan) {
    var out = new ArrayList<ObjectNode>();
    var days = new ArrayList<JsonNode>();
    for (var d : plan.path("days")) days.add(d);
    days.sort(Comparator.comparingInt(d -> d.path("day").asInt()));
    for (var d : days) for (var s : d.path("stops")) out.add((ObjectNode) s);
    return out;
  }

  private void resolveOpen(ObjectNode nav, long ts) {
    for (var d : nav.withArray("deviations")) {
      if ("open".equals(d.path("status").asText())) ((ObjectNode) d).put("status", "resolved").put("decidedAt", ts);
    }
  }

  private ObjectNode resolvePoi(String tId, ObjectNode tripRow, String poiId) {
    var poi = c.find("poi", poiId);
    var ms = new MapService(c);
    if (poi == null && !ms.amapReadyForPlanning()) {
      for (var p : Geo.allBuiltin()) if (poiId.equals(p.path("poiId").asText())) { poi = p.deepCopy(); break; }
    }
    if (poi == null) {
      String destination = tripRow.path("destination").asText("");
      for (var p : ms.planningPois(destination)) if (poiId.equals(p.path("poiId").asText())) { poi = p.deepCopy(); break; }
    }
    check(poi != null, 51001);
    poi.remove("distanceM");
    if (!poi.hasNonNull("coordinateSystem")) poi.put("coordinateSystem", "GCJ02");
    c.db.documents("poi").upsert(c.user, poiId, "", poi.toString());
    return poi;
  }

  private void applyRoute(ObjectNode nav, ObjectNode from, ObjectNode stop, String mode) {
    var route = detailRoute(from, stop, mode);
    setRouteFields(nav, route);
    nav.set("alternatives", alternatives(from, stop, mode));
  }

  private ObjectNode detailRoute(ObjectNode from, ObjectNode stop, String mode) {
    return new MapService(c).routeDetail(fromWrapper(from), (ObjectNode) stop.get("poi"), mode);
  }

  private void setRouteFields(ObjectNode nav, ObjectNode route) {
    nav.set("polyline", route.get("polyline"));
    nav.put("distanceM", route.path("distanceM").asInt());
    nav.put("durationSec", route.path("durationSec").asInt());
    if (route.has("trafficLights")) nav.set("trafficLights", route.get("trafficLights")); else nav.putNull("trafficLights");
    if (route.has("traffic")) nav.set("traffic", route.get("traffic")); else nav.putNull("traffic");
    nav.set("steps", route.get("steps"));
    nav.put("provider", route.path("provider").asText("amap"));
  }

  private void refresh(ObjectNode nav) {
    ObjectNode from = (ObjectNode) nav.get("from");
    ObjectNode stop = (ObjectNode) nav.get("nextStop");
    String mode = nav.path("mode").asText("walk");
    // 20.3: refresh only the current mode's route/ETA/traffic/steps; keep estimates of other modes
    setRouteFields(nav, detailRoute(from, stop, mode));
    nav.put("updatedAt", now());
  }

  private ArrayNode steps(ObjectNode stop, String mode, ObjectNode route) {
    var out = new ArrayNode(JSON.getNodeFactory());
    out.add(obj(
      "instruction", "沿" + modeLabel(mode) + "路线前往" + stop.path("poi").path("name").asText(),
      "distanceM", route.path("distanceM").asInt(),
      "durationSec", route.path("durationSec").asInt()
    ));
    return out;
  }

  private ArrayNode alternatives(ObjectNode from, ObjectNode stop, String primaryMode) {
    var out = new ArrayNode(JSON.getNodeFactory());
    for (var m : MODES) {
      Integer dur = null;
      try {
        var r = new MapService(c).route(fromWrapper(from), (ObjectNode) stop.get("poi"), m);
        dur = r.path("durationSec").asInt();
      } catch (Fault f) {
        // unavailable by this mode -> null, never fabricate
      }
      out.add(obj("mode", m, "durationSec", dur));
    }
    return out;
  }

  private ObjectNode view(ObjectNode nav) {
    var out = select(nav, NAV_VIEW);
    for (String k : List.of("trafficLights", "traffic")) if (!out.has(k)) out.putNull(k);
    return out;
  }

  /** Nearest point on the polyline, using a local equirectangular projection around the point. */
  private ObjectNode nearestOnLine(ObjectNode point, JsonNode line) {
    double plng = point.path("lng").asDouble(), plat = point.path("lat").asDouble();
    if (line == null || line.size() == 0) return Geo.point(plng, plat);
    if (line.size() == 1) return Geo.point(line.get(0).path("lng").asDouble(), line.get(0).path("lat").asDouble());
    double kx = 111320.0 * Math.cos(Math.toRadians(plat));
    double ky = 110540.0;
    double bestD = Double.MAX_VALUE, bestLng = plng, bestLat = plat;
    for (int i = 0; i + 1 < line.size(); i++) {
      double ax = (line.get(i).path("lng").asDouble() - plng) * kx, ay = (line.get(i).path("lat").asDouble() - plat) * ky;
      double bx = (line.get(i + 1).path("lng").asDouble() - plng) * kx, by = (line.get(i + 1).path("lat").asDouble() - plat) * ky;
      double dx = bx - ax, dy = by - ay;
      double len2 = dx * dx + dy * dy;
      double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / len2));
      double px = ax + t * dx, py = ay + t * dy;
      double d = Math.hypot(px, py);
      if (d < bestD) {
        bestD = d;
        bestLng = line.get(i).path("lng").asDouble() + t * (line.get(i + 1).path("lng").asDouble() - line.get(i).path("lng").asDouble());
        bestLat = line.get(i).path("lat").asDouble() + t * (line.get(i + 1).path("lat").asDouble() - line.get(i).path("lat").asDouble());
      }
    }
    return Geo.point(bestLng, bestLat);
  }
}
