package com.traveljournal.map.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import com.traveljournal.common.Base;
import java.util.*;

/**
 * Map adapter: uses the real AMap Web Service when a server-side key is configured and falls back
 * to the deterministic local model only when no key/provider is available.
 */
public class MapService extends Base {

  public MapService(Data c) {
    super(c);
  }

  private boolean amapReady() {
    AmapClient client = AmapClient.get();
    return client != null && client.available();
  }

  public boolean amapReadyForPlanning() {
    return amapReady();
  }

  private ObjectNode amapPage(ArrayNode list, int total, int pageNum, int pageSize) {
    return obj(
      "list", list, "total", total, "pages", (total + pageSize - 1) / pageSize,
      "pageNum", pageNum, "pageSize", pageSize
    );
  }

  private static String clean(String s) {
    if (s == null) return "";
    String out = s.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").trim();
    return out.equals("[]") ? "" : out;
  }

  private static int intVal(JsonNode n) {
    if (n == null || n.isNull() || n.isMissingNode()) return 0;
    if (n.isNumber()) return (int) Math.round(n.asDouble());
    try {
      return (int) Math.round(Double.parseDouble(n.asText("").trim()));
    } catch (Exception e) {
      return 0;
    }
  }

  private static String coord(double lng, double lat) {
    return String.format(Locale.ROOT, "%.6f,%.6f", lng, lat);
  }

  private static void appendPolyline(ArrayNode line, JsonNode polyNode) {
    if (polyNode == null || polyNode.isNull() || !polyNode.isTextual()) return;
    String s = polyNode.asText("").trim();
    if (s.isEmpty()) return;
    for (String pair : s.split(";")) {
      String[] parts = pair.split(",");
      if (parts.length < 2) continue;
      try {
        ObjectNode pt = Geo.point(Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim()));
        if (!line.isEmpty()) {
          JsonNode last = line.get(line.size() - 1);
          if (Math.abs(last.path("lng").asDouble() - pt.path("lng").asDouble()) < 1e-7
            && Math.abs(last.path("lat").asDouble() - pt.path("lat").asDouble()) < 1e-7) continue;
        }
        line.add(pt);
      } catch (Exception ignored) {}
    }
  }

  private static void downsample(ArrayNode line, int max) {
    int n = line.size();
    if (n <= max || max < 2) return;
    var out = new ArrayNode(JSON.getNodeFactory());
    for (int i = 0; i < max; i++) {
      int idx = (int) Math.round((double) i * (n - 1) / (max - 1));
      out.add(line.get(idx));
    }
    line.removeAll();
    line.addAll(out);
  }

  private ObjectNode poiFromAmap(JsonNode raw, String cityHint, boolean withDistance) {
    String amapId = raw.path("id").asText("").trim();
    String locStr = raw.path("location").asText("").trim();
    if (amapId.isEmpty() || !locStr.contains(",")) return null;
    String[] parts = locStr.split(",");
    if (parts.length < 2) return null;
    double lng, lat;
    try {
      lng = Double.parseDouble(parts[0].trim());
      lat = Double.parseDouble(parts[1].trim());
    } catch (Exception e) {
      return null;
    }
    String name = clean(raw.path("name").asText(""));
    if (name.isEmpty()) return null;
    String city = cityHint == null ? "" : cityHint.trim();
    if (city.isEmpty()) city = raw.path("cityname").asText("");
    String address = clean(raw.path("address").asText(""));
    ObjectNode poi = obj(
      "poiId", "amap_" + amapId,
      "name", name,
      "city", city,
      "address", address,
      "coordinateSystem", "GCJ02",
      "location", Geo.point(lng, lat)
    );
    if (withDistance) {
      int d = raw.has("distance") ? intVal(raw.get("distance")) : 0;
      poi.put("distanceM", d);
    }
    return poi;
  }

  public ObjectNode searchPois() {
    String keyword = c.params.getOrDefault("keyword", "").trim();
    String city = c.params.getOrDefault("city", "").trim();
    int pageNum = Integer.parseInt(c.params.getOrDefault("pageNum", "1"));
    int pageSize = Integer.parseInt(c.params.getOrDefault("pageSize", "10"));
    if (amapReady()) {
      if (keyword.isEmpty()) return amapPage(JSON.createArrayNode(), 0, pageNum, pageSize);
      String k = keyword;
      if (k.equals("全部") || k.equals("热门") || k.equals("好玩")) k = "景点";
      var params = new LinkedHashMap<String, String>();
      params.put("keywords", k);
      params.put("city", city);
      if (!city.isEmpty()) params.put("citylimit", "true");
      params.put("offset", String.valueOf(Math.min(25, Math.max(1, pageSize))));
      params.put("page", String.valueOf(pageNum));
      params.put("extensions", "base");
      ObjectNode res = AmapClient.get().call("/v3/place/text", params);
      int total = res.path("count").asInt(0);
      var list = new ArrayNode(JSON.getNodeFactory());
      for (var raw : res.path("pois")) {
        ObjectNode p = poiFromAmap(raw, city, false);
        if (p == null) continue;
        remember(p);
        if (list.size() < pageSize) {
          var copy = p.deepCopy();
          copy.put("distanceM", 0);
          copy.remove("distanceM");
          list.add(copy);
        }
      }
      return amapPage(list, total, pageNum, pageSize);
    }
    String k = keyword.toLowerCase();
    var matched = new ArrayList<ObjectNode>();
    for (var poi : Geo.cityPois(city)) {
      String name = poi.path("name").asText();
      boolean generic = k.equals("景点") || k.equals("全部") || k.equals("热门") || k.equals("好玩") || k.equals("美食");
      if (name.contains(keyword) || (k.length() >= 2 && name.toLowerCase().contains(k)) || generic) {
        matched.add(poi);
      }
    }
    for (var poi : matched) remember(poi);
    return page(matched);
  }

  /**
   * Around search used by both 5.2 and navigation suggestions. Returns standardized POIs with
   * straight-line distanceM (meters), sorted by distance.
   */
  public List<ObjectNode> nearbyRaw(JsonNode point, int radius, int limit) {
    double lng = point.path("lng").asDouble(), lat = point.path("lat").asDouble();
    var hit = new ArrayList<ObjectNode>();
    if (amapReady()) {
      var params = new LinkedHashMap<String, String>();
      params.put("location", coord(lng, lat));
      params.put("radius", String.valueOf(Math.max(1, Math.min(5000, radius))));
      params.put("offset", String.valueOf(Math.min(25, Math.max(1, limit))));
      params.put("page", "1");
      params.put("extensions", "base");
      ObjectNode res = AmapClient.get().call("/v3/place/around", params);
      for (var raw : res.path("pois")) {
        ObjectNode p = poiFromAmap(raw, "", true);
        if (p == null) continue;
        if (p.path("distanceM").asInt(0) > radius) continue;
        var stored = p.deepCopy();
        stored.remove("distanceM");
        remember(stored);
        hit.add(p);
      }
      hit.sort(Comparator.comparingInt((ObjectNode n) -> n.path("distanceM").asInt())
        .thenComparing(n -> n.path("poiId").asText()));
      return hit;
    }
    var all = new LinkedHashMap<String, ObjectNode>();
    for (var poi : Geo.allBuiltin()) all.put(poi.path("poiId").asText(), poi);
    for (var poi : c.list("poi", "")) {
      if (poi.has("location") && !all.containsKey(poi.path("poiId").asText())) all.put(poi.path("poiId").asText(), poi);
    }
    for (var poi : all.values()) {
      JsonNode loc = poi.path("location");
      if (!loc.has("lng") || !loc.has("lat")) continue;
      double d = Geo.distance(lng, lat, loc.path("lng").asDouble(), loc.path("lat").asDouble());
      if (d > radius) continue;
      var copy = poi.deepCopy();
      copy.put("distanceM", Math.round(d));
      hit.add(copy);
    }
    hit.sort(Comparator.comparingLong((ObjectNode n) -> n.path("distanceM").asLong()).thenComparing(n -> n.path("poiId").asText()));
    for (var poi : hit) {
      var src = poi.deepCopy();
      src.remove("distanceM");
      var known = c.find("poi", src.path("poiId").asText());
      if (known == null || !known.has("location")) remember(src);
    }
    if (hit.size() > limit) return new ArrayList<>(hit.subList(0, limit));
    return hit;
  }

  public ObjectNode nearbyPois() {
    double lng = Double.parseDouble(c.params.get("lng"));
    double lat = Double.parseDouble(c.params.get("lat"));
    int radius = Integer.parseInt(c.params.getOrDefault("radiusM", "1000"));
    int pageNum = Integer.parseInt(c.params.getOrDefault("pageNum", "1"));
    int pageSize = Integer.parseInt(c.params.getOrDefault("pageSize", "10"));
    if (amapReady()) {
      ObjectNode point = obj("lng", lng, "lat", lat);
      int offset = Math.min(25, Math.max(1, pageSize));
      var params = new LinkedHashMap<String, String>();
      params.put("location", coord(lng, lat));
      params.put("radius", String.valueOf(Math.max(1, Math.min(5000, radius))));
      params.put("offset", String.valueOf(offset));
      params.put("page", String.valueOf(pageNum));
      params.put("extensions", "base");
      ObjectNode res = AmapClient.get().call("/v3/place/around", params);
      int total = res.path("count").asInt(0);
      var list = new ArrayNode(JSON.getNodeFactory());
      for (var raw : res.path("pois")) {
        ObjectNode p = poiFromAmap(raw, "", true);
        if (p == null) continue;
        if (p.path("distanceM").asInt(0) > radius) continue;
        var stored = p.deepCopy();
        stored.remove("distanceM");
        remember(stored);
        if (list.size() < pageSize) list.add(p);
      }
      return amapPage(list, total, pageNum, pageSize);
    }
    var all = new LinkedHashMap<String, ObjectNode>();
    for (var poi : Geo.allBuiltin()) all.put(poi.path("poiId").asText(), poi);
    for (var poi : c.list("poi", "")) {
      if (poi.has("location") && !all.containsKey(poi.path("poiId").asText())) all.put(poi.path("poiId").asText(), poi);
    }
    var hit = new ArrayList<ObjectNode>();
    for (var poi : all.values()) {
      JsonNode loc = poi.path("location");
      if (!loc.has("lng") || !loc.has("lat")) continue;
      double d = Geo.distance(lng, lat, loc.path("lng").asDouble(), loc.path("lat").asDouble());
      if (d > radius) continue;
      var copy = poi.deepCopy();
      copy.put("distanceM", Math.round(d));
      hit.add(copy);
    }
    hit.sort(Comparator.comparingLong((ObjectNode n) -> n.path("distanceM").asLong()).thenComparing(n -> n.path("poiId").asText()));
    for (var poi : hit) {
      var src = poi.deepCopy();
      src.remove("distanceM");
      var known = c.find("poi", src.path("poiId").asText());
      if (known == null || !known.has("location")) remember(src);
    }
    return page(hit);
  }

  /**
   * Destination POIs for plan generation: real AMap attraction search when available; local
   * deterministic POIs otherwise (or if the destination is not covered by AMap).
   */
  public List<ObjectNode> planningPois(String destination) {
    if (!amapReady() || destination == null || destination.isBlank()) return Geo.planningPois(destination);
    var params = new LinkedHashMap<String, String>();
    params.put("keywords", "景点");
    params.put("city", destination);
    params.put("citylimit", "true");
    params.put("offset", "10");
    params.put("page", "1");
    params.put("extensions", "base");
    ObjectNode res = AmapClient.get().call("/v3/place/text", params);
    var out = new ArrayList<ObjectNode>();
    for (var raw : res.path("pois")) {
      ObjectNode p = poiFromAmap(raw, destination, false);
      if (p == null) continue;
      remember(p);
      out.add(p);
    }
    if (out.isEmpty()) return Geo.planningPois(destination);
    return out;
  }

  public ObjectNode getRoute() {
    String fromId = c.body.path("fromPoiId").asText();
    String toId = c.body.path("toPoiId").asText();
    String mode = c.body.path("mode").asText();
    var from = poi(fromId);
    var to = poi(toId);
    var seg = route(from, to, mode);
    var out = obj("fromPoiId", fromId, "toPoiId", toId);
    out.setAll(seg);
    return out;
  }

  /** POI lookup for planning: own trip POIs first, then global POI library. */
  public ObjectNode poi(String poiId) {
    var p = c.find("poi", poiId);
    check(p != null, 51001);
    return p;
  }

  public void remember(ObjectNode poi) {
    // global POI rows share a per-user namespace because owner_id is part of every key
    if (poi.has("distanceM")) {
      var copy = poi.deepCopy();
      copy.remove("distanceM");
      poi = copy;
    }
    c.db.documents("poi").upsert(c.user, poi.path("poiId").asText(), "", poi.toString());
  }

  /** Standard route result stored in plans (no provider steps/traffic extras). */
  public ObjectNode route(ObjectNode from, ObjectNode to, String mode) {
    ObjectNode detail = routeDetail(from, to, mode);
    ObjectNode out = detail.deepCopy();
    out.remove(List.of("steps", "trafficLights", "traffic", "provider"));
    return out;
  }

  /** Detailed route used by navigation (steps, traffic lights, traffic text, provider). */
  public ObjectNode routeDetail(ObjectNode from, ObjectNode to, String mode) {
    JsonNode a = from.path("location"), b = to.path("location");
    check(a.has("lng") && a.has("lat") && b.has("lng") && b.has("lat"), 51005);
    double lng1 = a.path("lng").asDouble(), lat1 = a.path("lat").asDouble();
    double lng2 = b.path("lng").asDouble(), lat2 = b.path("lat").asDouble();
    double straight = Geo.distance(lng1, lat1, lng2, lat2);
    check(straight > 0.5, 51005);
    if (!amapReady()) return localRoute(from, to, mode, lng1, lat1, lng2, lat2, straight);
    AmapClient client = AmapClient.get();
    var params = new LinkedHashMap<String, String>();
    params.put("origin", coord(lng1, lat1));
    params.put("destination", coord(lng2, lat2));
    String path;
    switch (mode == null ? "walk" : mode) {
      case "drive" -> {
        path = "/v3/direction/driving";
        params.put("extensions", "all");
      }
      case "cycle" -> path = "/v4/direction/bicycling";
      case "transit" -> {
        path = "/v3/direction/transit/integrated";
        String city = from.path("city").asText("");
        if (city.isBlank()) city = to.path("city").asText("");
        if (city.isBlank()) throw new Fault(51005);
        params.put("city", city);
        params.put("cityd", city);
        params.put("strategy", "0");
        params.put("nightflag", "0");
      }
      default -> path = "/v3/direction/walking";
    }
    ObjectNode res = client.call(path, params);
    return parseAmapRoute(res, mode == null ? "walk" : mode, to, lng1, lat1, lng2, lat2);
  }

  private ObjectNode parseAmapRoute(ObjectNode res, String mode, ObjectNode to, double lng1, double lat1, double lng2, double lat2) {
    if ("transit".equals(mode)) return parseTransit(res, to, lng1, lat1, lng2, lat2);
    JsonNode paths = "cycle".equals(mode) ? res.path("data").path("paths") : res.path("route").path("paths");
    if (!paths.isArray() || paths.isEmpty()) throw new Fault(51005);
    JsonNode p = paths.get(0);
    int distance = intVal(p.path("distance"));
    int duration = intVal(p.path("duration"));
    var poly = new ArrayNode(JSON.getNodeFactory());
    var steps = new ArrayNode(JSON.getNodeFactory());
    String traffic = null;
    for (var st : p.path("steps")) {
      appendPolyline(poly, st.path("polyline"));
      String instr = clean(st.path("instruction").asText(""));
      if (instr.isEmpty()) instr = modeLabel(mode) + "路线";
      int sd = intVal(st.path("distance"));
      int sdur = intVal(st.path("duration"));
      if (sd <= 0 && sdur <= 0 && !st.has("polyline")) continue;
      steps.add(obj("instruction", instr, "distanceM", Math.max(0, sd), "durationSec", Math.max(0, sdur)));
      if ("drive".equals(mode)) {
        String t = st.path("traffic").asText("").trim();
        if (!t.isEmpty() && (traffic == null || !traffic.contains(t))) {
          traffic = traffic == null ? t : traffic + "；" + t;
        }
      }
    }
    if (poly.isEmpty()) {
      poly.add(Geo.point(lng1, lat1)).add(Geo.point(lng2, lat2));
    }
    downsample(poly, 400);
    if (steps.isEmpty()) {
      steps.add(obj("instruction", "沿" + modeLabel(mode) + "路线前往" + to.path("name").asText(),
        "distanceM", Math.max(0, distance), "durationSec", Math.max(0, duration)));
    }
    Integer lights = null;
    if ("drive".equals(mode)) {
      String tl = p.path("traffic_lights").asText("").trim();
      if (!tl.isEmpty()) {
        try { lights = Integer.parseInt(tl); } catch (Exception ignored) {}
      }
    }
    ObjectNode out = obj(
      "mode", mode, "distanceM", Math.max(0, distance), "durationSec", Math.max(0, duration),
      "coordinateSystem", "GCJ02", "polyline", poly,
      "steps", steps, "provider", "amap"
    );
    if (lights == null) out.putNull("trafficLights"); else out.put("trafficLights", lights);
    out.put("traffic", traffic);
    return out;
  }

  private ObjectNode parseTransit(ObjectNode res, ObjectNode to, double lng1, double lat1, double lng2, double lat2) {
    JsonNode transits = res.path("route").path("transits");
    if (!transits.isArray() || transits.isEmpty()) throw new Fault(51005);
    JsonNode chosen = null;
    int best = Integer.MAX_VALUE;
    for (var tr : transits) {
      int dur = intVal(tr.path("duration"));
      if (dur > 0 && dur < best) { best = dur; chosen = tr; }
    }
    if (chosen == null) chosen = transits.get(0);
    int distance = intVal(chosen.path("distance"));
    int duration = intVal(chosen.path("duration"));
    var poly = new ArrayNode(JSON.getNodeFactory());
    var steps = new ArrayNode(JSON.getNodeFactory());
    for (var seg : chosen.path("segments")) {
      var walking = seg.path("walking");
      for (var st : walking.path("steps")) {
        appendPolyline(poly, st.path("polyline"));
      }
      var buslines = seg.path("bus").path("buslines");
      if (buslines.isArray() && !buslines.isEmpty()) {
        JsonNode bus = buslines.get(0);
        appendPolyline(poly, bus.path("polyline"));
        String name = clean(bus.path("name").asText("公交"));
        String dep = clean(bus.path("departure_stop").path("name").asText(""));
        String arr = clean(bus.path("arrival_stop").path("name").asText(""));
        String instr = "乘坐" + name + (dep.isEmpty() ? "" : "，在" + dep + "上车") + (arr.isEmpty() ? "" : "，到" + arr + "下车");
        steps.add(obj("instruction", instr, "distanceM", Math.max(0, intVal(bus.path("distance"))),
          "durationSec", Math.max(0, intVal(bus.path("duration")))));
      }
      var railway = seg.path("railway");
      if (railway.isObject() && railway.hasNonNull("name")) {
        String dep = clean(railway.path("departure_stop").path("name").asText(""));
        String arr = clean(railway.path("arrival_stop").path("name").asText(""));
        steps.add(obj("instruction", "乘坐" + clean(railway.path("name").asText("列车"))
          + (dep.isEmpty() ? "" : "，从" + dep + "出发") + (arr.isEmpty() ? "" : "，到" + arr + "下车"),
          "distanceM", Math.max(0, intVal(railway.path("distance"))),
          "durationSec", Math.max(0, intVal(railway.path("time")))));
      }
    }
    if (poly.isEmpty()) poly.add(Geo.point(lng1, lat1)).add(Geo.point(lng2, lat2));
    downsample(poly, 400);
    if (steps.isEmpty()) {
      steps.add(obj("instruction", "乘坐公交前往" + to.path("name").asText(),
        "distanceM", Math.max(0, distance), "durationSec", Math.max(0, duration)));
    }
    ObjectNode out = obj(
      "mode", "transit", "distanceM", Math.max(0, distance), "durationSec", Math.max(0, duration),
      "coordinateSystem", "GCJ02", "polyline", poly,
      "steps", steps, "provider", "amap"
    );
    out.putNull("trafficLights");
    out.putNull("traffic");
    return out;
  }

  private ObjectNode localRoute(ObjectNode from, ObjectNode to, String mode,
    double lng1, double lat1, double lng2, double lat2, double straight) {
    double factor = switch (mode) {
      case "walk" -> 1.28;
      case "cycle" -> 1.22;
      case "drive" -> 1.38;
      default -> 1.3;
    };
    int distanceM = (int) Math.max(1, Math.round(straight * factor));
    double speed = switch (mode == null ? "walk" : mode) {
      case "drive" -> 8.6;
      case "cycle" -> 4.2;
      case "transit" -> 5.5;
      default -> 1.3;
    };
    int durationSec = (int) Math.max(1, Math.round(distanceM / speed));
    var line = new ArrayNode(JSON.getNodeFactory());
    line.add(Geo.point(lng1, lat1));
    if ("transit".equals(mode)) {
      line.add(Geo.point(lng1 + (lng2 - lng1) * 0.28, lat1 + (lat2 - lat1) * 0.36 + 0.0006));
      line.add(Geo.point(lng1 + (lng2 - lng1) * 0.66, lat1 + (lat2 - lat1) * 0.7 - 0.0004));
    } else {
      double bend = (mode != null && mode.equals("drive")) ? 0.09 : -0.06;
      line.add(Geo.point(lng1 + (lng2 - lng1) * 0.5 - (lat2 - lat1) * bend, lat1 + (lat2 - lat1) * 0.5 + (lng2 - lng1) * bend));
    }
    line.add(Geo.point(lng2, lat2));
    var steps = new ArrayNode(JSON.getNodeFactory());
    steps.add(obj("instruction", "沿" + modeLabel(mode) + "路线前往" + to.path("name").asText(),
      "distanceM", distanceM, "durationSec", durationSec));
    ObjectNode out = obj(
      "mode", mode, "distanceM", distanceM, "durationSec", durationSec,
      "coordinateSystem", "GCJ02", "polyline", line,
      "steps", steps, "trafficLights", null, "traffic", null, "provider", "amap"
    );
    return out;
  }

  private static String modeLabel(String mode) {
    return switch (mode == null ? "walk" : mode) {
      case "drive" -> "驾车";
      case "transit" -> "公交";
      case "cycle" -> "骑行";
      default -> "步行";
    };
  }
}
