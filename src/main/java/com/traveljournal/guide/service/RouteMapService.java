package com.traveljournal.guide.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.*;
import javax.imageio.ImageIO;

/** B5 transparent route previews (21.5) and confirmed imports into library / journal (21.6). */
public class RouteMapService extends Base {

  private static final int IMG_W = 800, IMG_H = 600, PAD = 64;

  public RouteMapService(Data c) {
    super(c);
  }

  /** 21.5 render transparent PNG, never writes materials or journals. */
  public Object routePreview() {
    var tripRow = c.get("trip", trip);
    String source = s("source");
    int sourceVersion = b.path("sourceVersion").asInt();
    List<List<double[]>> lines = new ArrayList<>();
    List<double[]> nodes = new ArrayList<>();
    if ("planned".equals(source)) {
      var plan = c.find("plan", trip);
      check(
        plan != null &&
          plan.path("planVersion").asInt() == sourceVersion &&
          tripRow.path("planVersion").asInt() == sourceVersion,
        63005
      );
      for (var day : plan.path("days")) {
        for (var seg : day.path("segments")) {
          var line = toLine(seg.path("polyline"));
          if (line.size() >= 2) lines.add(line);
        }
        for (var stop : day.path("stops")) {
          var loc = stop.path("poi").path("location");
          if (loc.has("lng") && loc.has("lat")) nodes.add(new double[] { loc.path("lng").asDouble(), loc.path("lat").asDouble() });
        }
      }
      // fallback: no segments but stops exist -> connect consecutive stops of the same day
      if (lines.isEmpty()) {
        for (var day : plan.path("days")) {
          List<double[]> pts = new ArrayList<>();
          for (var stop : day.path("stops")) {
            var loc = stop.path("poi").path("location");
            if (loc.has("lng") && loc.has("lat")) pts.add(new double[] { loc.path("lng").asDouble(), loc.path("lat").asDouble() });
          }
          if (pts.size() >= 2) lines.add(pts);
        }
      }
    } else {
      var track = c.find("track", trip);
      check(track != null && track.path("version").asInt() == sourceVersion, 63005);
      var pts = toLine(track.path("points"));
      if (pts.size() >= 2) lines.add(pts);
      nodes.addAll(pts);
    }
    int distinct = (int) lines.stream().flatMap(List::stream).map(p -> Math.round(p[0] * 1e6) + ":" + Math.round(p[1] * 1e6)).distinct().count();
    check(distinct >= 2, 63003);
    byte[] png = render(lines, nodes);
    String previewId = "prev_" + id().substring(0, 16);
    String rel = "previews/" + previewId + ".png";
    MediaFiles.write(rel, png);
    long exp = now() + 1800;
    String token = id() + id();
    var doc = obj(
      "previewId", previewId, "tripId", trip, "source", source, "sourceVersion", sourceVersion,
      "filePath", rel, "accessToken", token, "expireAt", exp, "createdAt", now()
    );
    c.put("preview", previewId, trip, doc);
    String url = MediaFiles.base() + "/media/previews/" + previewId + "?owner=" + c.user + "&token=" + token + "&expires=" + exp;
    return obj("previewId", previewId, "url", url, "expireAt", exp);
  }

  private static List<double[]> toLine(JsonNode arr) {
    List<double[]> out = new ArrayList<>();
    if (arr == null || !arr.isArray()) return out;
    for (var p : arr) {
      if (p.has("lng") && p.has("lat")) out.add(new double[] { p.path("lng").asDouble(), p.path("lat").asDouble() });
    }
    return out;
  }

  private byte[] render(List<List<double[]>> lines, List<double[]> nodes) {
    double minLng = Double.MAX_VALUE, maxLng = -Double.MAX_VALUE, minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
    for (var line : lines) for (var p : line) {
      minLng = Math.min(minLng, p[0]); maxLng = Math.max(maxLng, p[0]);
      minLat = Math.min(minLat, p[1]); maxLat = Math.max(maxLat, p[1]);
    }
    for (var p : nodes) {
      minLng = Math.min(minLng, p[0]); maxLng = Math.max(maxLng, p[0]);
      minLat = Math.min(minLat, p[1]); maxLat = Math.max(maxLat, p[1]);
    }
    // uniform (aspect preserving) local projection; x uses cos(midLat) correction scaled into pixels
    double cosMid = Math.max(0.1, Math.cos(Math.toRadians((minLat + maxLat) / 2)));
    double dx = (maxLng - minLng) * cosMid, dy = maxLat - minLat;
    double availW = IMG_W - 2.0 * PAD, availH = IMG_H - 2.0 * PAD;
    double scale = Math.min(dx > 1e-12 ? availW / dx : Double.MAX_VALUE, dy > 1e-12 ? availH / dy : Double.MAX_VALUE);
    if (!Double.isFinite(scale)) scale = 1;
    double contentW = dx * scale, contentH = dy * scale;
    double offX = (IMG_W - contentW) / 2.0, offY = (IMG_H - contentH) / 2.0;

    BufferedImage img = new BufferedImage(IMG_W, IMG_H, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = img.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    // no background fill: canvas stays fully transparent
    Color lineColor = new Color(0x1D, 0x6F, 0xB8, 255);
    g.setColor(lineColor);
    g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    for (var line : lines) {
      Path2D.Double path = new Path2D.Double();
      for (int i = 0; i < line.size(); i++) {
        double x = offX + (line.get(i)[0] - minLng) * cosMid * scale;
        double y = offY + contentH - (line.get(i)[1] - minLat) * scale;
        if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
      }
      g.draw(path);
    }
    // nodes: small dots on the route endpoints/intermediate stops
    g.setStroke(new BasicStroke(3f));
    for (var p : nodes) {
      double x = offX + (p[0] - minLng) * cosMid * scale;
      double y = offY + contentH - (p[1] - minLat) * scale;
      Ellipse2D.Double dot = new Ellipse2D.Double(x - 8, y - 8, 16, 16);
      g.setColor(new Color(0xFF, 0xFF, 0xFF, 255));
      g.fill(dot);
      g.setColor(lineColor);
      g.draw(dot);
    }
    g.dispose();
    try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
      ImageIO.write(img, "png", bos);
      return bos.toByteArray();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  /** 21.6 confirmed import. */
  public Object importMap() {
    var tripRow = c.get("trip", trip);
    String previewId = s("previewId");
    var preview = c.find("preview", previewId);
    check(preview != null && trip.equals(preview.path("tripId").asText()), 71004);
    check(preview.path("expireAt").asLong() > now(), 71004);
    String source = preview.path("source").asText("planned");
    int sourceVersion = preview.path("sourceVersion").asInt();
    if ("planned".equals(source)) {
      var plan = c.find("plan", trip);
      check(
        plan != null && plan.path("planVersion").asInt() == sourceVersion && tripRow.path("planVersion").asInt() == sourceVersion,
        63005
      );
    } else {
      var track = c.find("track", trip);
      check(track != null && track.path("version").asInt() == sourceVersion, 63005);
    }
    String target = s("target");
    String journalId = s("journalId");
    ObjectNode journal = null;
    if ("journal".equals(target)) {
      check(!journalId.isEmpty() && b.hasNonNull("version"), 10002);
      journal = c.get("journal", journalId);
      check(trip.equals(journal.path("tripId").asText()), 70006);
      check(journal.path("version").asInt() == b.path("version").asInt(), 70002);
    }
    String rel = preview.path("filePath").asText("");
    check(!rel.isEmpty() && MediaFiles.exists(rel), 71004);
    byte[] png = MediaFiles.read(rel);
    long ts = now();
    String mid = "m_" + id().substring(0, 16);
    String fileRel = "private/" + trip + "/" + mid + ".png";
    MediaFiles.write(fileRel, png);
    String token = id() + id();
    long exp = ts + 1800;
    var material = obj(
      "materialId", mid, "tripId", trip, "poiId", null, "poiName", null,
      "tags", JSON.createArrayNode(), "type", "image", "source", "route", "purpose", "library",
      "size", png.length, "mimeType", "image/png", "width", IMG_W, "height", IMG_H,
      "durationMs", null, "thumbnailUrl", null, "thumbnailExpireAt", null, "capturedAt", null,
      "version", 1, "createdAt", ts, "updatedAt", ts, "processing", "organized",
      "usedInJournal", false, "usedInGeneration", false,
      "accessToken", token, "expireAt", exp, "filePath", fileRel,
      "previewId", previewId, "routeSource", source, "routeSourceVersion", sourceVersion
    );
    c.put("material", mid, trip, material);
    if ("library".equals(target)) {
      return obj("materialId", mid);
    }
    var blocks = journal.withArray("blocks");
    String blockId = "blk_" + id().substring(0, 12);
    var block = obj("blockId", blockId, "type", "route", "materialId", mid, "routeSource", source);
    blocks.add(block);
    int nextVersion = journal.path("version").asInt() + 1;
    journal.put("version", nextVersion).put("blockCount", blocks.size()).put("updatedAt", now());
    c.put("journal", journalId, trip, journal);
    var jAck = obj("journalId", journalId, "version", nextVersion, "blockCount", blocks.size(), "updatedAt", journal.path("updatedAt").asLong());
    return obj("materialId", mid, "journal", jAck, "blockId", blockId);
  }
}
