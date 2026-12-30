package com.traveljournal.community.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import com.traveljournal.community.mapper.PostMapper;
import com.traveljournal.share.service.ShareService;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * B6 community snapshots: explicit publication, public feed/detail with guest access, and
 * independent short-lived public media. Published documents are immutable snapshots: later edits
 * of the source journal never change them. Withdrawing invalidates the public detail and share
 * link immediately.
 */
public class CommunityService extends Base {

  private static final long PUBLIC_URL_TTL = 1800L;
  private static final Set<String> TEXT_BLOCK_TYPES = Set.of(
    "title",
    "text",
    "itinerary",
    "observation",
    "expense"
  );
  private static final Set<String> BLOCK_TYPES = Set.of(
    "title",
    "text",
    "image",
    "video",
    "audio",
    "itinerary",
    "observation",
    "route",
    "expense",
    "live_photo"
  );

  public CommunityService(Data c) {
    super(c);
  }

  // ------------------------------------------------------------------ publication
  public Object publication() {
    c.get("journal", p("id"));
    var pub = c.find("publication", p("id"));
    return pub == null
      ? obj("postId", null, "status", "private")
      : viewPublication(pub);
  }

  public Object publish() {
    String journalId = s("journalId");
    var journal = c.get("journal", journalId);
    int requestedVersion = b.path("version").asInt();
    check(journal.path("version").asInt() == requestedVersion, 70002);
    String tripId = journal.path("tripId").asText();
    String visibility = s("visibility");
    var old = c.find("publication", journalId);

    if ("private".equals(visibility)) {
      if (old == null) {
        var np = obj(
          "postId",
          null,
          "status",
          "private",
          "journalVersion",
          requestedVersion,
          "updatedAt",
          now()
        );
        c.put("publication", journalId, tripId, np);
        return viewPublication(np);
      }
      String oldPostId = old.path("postId").asText("");
      if (!oldPostId.isEmpty()) retirePost(oldPostId);
      old.put("status", "private").put("journalVersion", requestedVersion).put("updatedAt", now());
      old.remove("reason");
      c.put("publication", journalId, tripId, old);
      return viewPublication(old);
    }

    check("public".equals(visibility), 10001);
    if (old != null) {
      String oldStatus = old.path("status").asText();
      String oldPostId = old.path("postId").asText("");
      if ("reviewing".equals(oldStatus)) throw new Fault(71001);
      if (
        "published".equals(oldStatus) &&
        old.path("journalVersion").asInt() == requestedVersion &&
        !oldPostId.isEmpty()
      ) {
        var existing = c.find("post", oldPostId);
        if (
          existing != null &&
          "public".equals(existing.path("visibility").asText()) &&
          "published".equals(existing.path("status").asText())
        ) {
          return viewPublication(old);
        }
        throw new Fault(71001);
      }
      // Editing and re-publishing or withdrawing and publishing again creates a new snapshot;
      // the previous public snapshot is retired and its old share link stays invalid.
      if (!oldPostId.isEmpty()) retirePost(oldPostId);
    }

    var snapshot = createSnapshot(journal, journalId, tripId, requestedVersion);
    c.db.posts().upsert(
      c.user,
      snapshot.path("postId").asText(),
      tripId,
      snapshot.toString()
    );
    var np = obj(
      "postId",
      snapshot.path("postId").asText(),
      "status",
      "published",
      "journalVersion",
      requestedVersion,
      "publishedAt",
      snapshot.path("publishedAt").asLong(),
      "updatedAt",
      now()
    );
    c.put("publication", journalId, tripId, np);
    return viewPublication(np);
  }

  private ObjectNode viewPublication(ObjectNode pub) {
    var out = obj("status", pub.path("status").asText("private"));
    if (pub.hasNonNull("postId") && !pub.path("postId").asText("").isEmpty()) {
      out.put("postId", pub.path("postId").asText());
    } else {
      out.putNull("postId");
    }
    if (pub.hasNonNull("reason")) out.put("reason", pub.path("reason").asText());
    return out;
  }

  private void retirePost(String postId) {
    var post = c.find("post", postId);
    if (post == null) return;
    if (
      "public".equals(post.path("visibility").asText()) ||
      "published".equals(post.path("status").asText())
    ) {
      post.put("visibility", "private").put("status", "private").put("updatedAt", now());
      c.db.posts().upsert(c.user, postId, post.path("tripId").asText(""), post.toString());
    }
  }

  // ------------------------------------------------------------------ public snapshot creation
  private ObjectNode createSnapshot(ObjectNode journal, String journalId, String tripId, int reqVersion) {
    String title = journal.path("title").asText("").trim();
    check(!title.isEmpty() && title.codePointCount(0, title.length()) <= 60, 71002);
    String author = "";
    var profile = c.find("profile", c.user);
    if (profile != null) author = profile.path("profile").path("nickname").asText("").trim();
    if (author.isEmpty()) author = "旅行者";
    if (author.codePointCount(0, author.length()) > 40) author = author.substring(0, author.offsetByCodePoints(0, 40));

    String postId = "post_" + id().substring(0, 20);
    long ts = now();
    String token = id() + id();
    var publicFiles = obj();
    var blocksOut = new ArrayNode(JSON.getNodeFactory());
    int idx = 0;
    for (var block : journal.path("blocks")) {
      var pb = publicBlock(block, postId, publicFiles, idx, tripId);
      if (pb != null) {
        blocksOut.add(pb);
        idx++;
      }
    }
    check(!blocksOut.isEmpty(), 71002);

    String coverFile = null;
    for (var pb : blocksOut) {
      String type = pb.path("type").asText();
      if (Set.of("image", "route", "live_photo").contains(type) && pb.hasNonNull("_preview")) {
        coverFile = pb.path("_preview").asText();
        break;
      }
      if ("video".equals(type) && pb.hasNonNull("_poster")) {
        coverFile = pb.path("_poster").asText();
        break;
      }
    }
    if (coverFile == null) {
      coverFile = "cover.png";
      MediaFiles.write("public/" + postId + "/" + coverFile, png(defaultCover()));
      publicFiles.put(coverFile, "image/png");
    }

    int pageCount;
    try {
      pageCount = Math.max(1, new ShareService(c).albumPageCount(journal));
    } catch (RuntimeException e) {
      pageCount = Math.max(1, (blocksOut.size() + 3) / 4);
    }
    var doc = obj(
      "postId", postId,
      "title", title,
      "author", author,
      "pageCount", pageCount,
      "publishedAt", ts,
      "updatedAt", ts,
      "visibility", "public",
      "status", "published",
      "likes", 0,
      "favorites", 0,
      "template", templateSnapshot(journal),
      "blocks", blocksOut,
      "blockCount", blocksOut.size(),
      "coverFile", coverFile,
      "publicFiles", publicFiles,
      "publicToken", token,
      "authorAccountId", c.user,
      "journalId", journalId,
      "journalVersion", reqVersion,
      "tripId", tripId,
      "createdAt", ts
    );
    return doc;
  }

  private ObjectNode templateSnapshot(ObjectNode journal) {
    var t = journal.path("template");
    if (
      t.isObject() &&
      t.has("templateId") && t.has("templateVersion") && t.has("name") &&
      t.has("background") && t.has("titleSize") && t.has("textSize") &&
      t.has("textColor") && t.has("gap") && t.has("padding")
    ) {
      return (ObjectNode) t.deepCopy();
    }
    return template();
  }

  /** Convert one private block into a safe public block; null means an empty text block is skipped. */
  private ObjectNode publicBlock(JsonNode block, String postId, ObjectNode publicFiles, int idx, String tripId) {
    String type = block.path("type").asText("");
    check(BLOCK_TYPES.contains(type), 71002);
    if (TEXT_BLOCK_TYPES.contains(type)) {
      var runsOut = new ArrayNode(JSON.getNodeFactory());
      for (var r : block.path("runs")) {
        if (!r.isObject()) continue;
        String text = r.path("text").asText("");
        if (text.isEmpty()) continue;
        var ro = obj("text", text);
        if (r.path("bold").isBoolean()) ro.put("bold", r.path("bold").asBoolean());
        if (r.path("italic").isBoolean()) ro.put("italic", r.path("italic").asBoolean());
        String color = r.path("color").asText("");
        if (color.matches("^#[0-9A-Fa-f]{6}$")) ro.put("color", color);
        runsOut.add(ro);
      }
      if (runsOut.isEmpty()) return null;
      var out = obj("type", type);
      out.set("runs", runsOut);
      copyTransform(block, out);
      return out;
    }

    String materialId = block.path("materialId").asText("");
    check(!materialId.isEmpty(), 71002);
    var m = c.find("material", materialId);
    check(m != null && tripId.equals(m.path("tripId").asText("")), 71002);
    if ("route".equals(type)) {
      check("route".equals(m.path("source").asText()), 71002);
    } else {
      check(type.equals(m.path("type").asText()), 71002);
    }
    String rel = m.path("filePath").asText("");
    check(!rel.isEmpty() && MediaFiles.exists(rel), 71002);
    byte[] raw;
    try {
      raw = MediaFiles.read(rel);
    } catch (RuntimeException e) {
      throw new Fault(71002);
    }
    check(raw.length > 0, 71002);

    if (Set.of("image", "route", "live_photo").contains(type)) {
      BufferedImage img = null;
      try (var in = new ByteArrayInputStream(raw)) {
        img = ImageIO.read(in);
      } catch (Exception ignored) {}
      check(img != null && img.getWidth() > 0 && img.getHeight() > 0, 71002);
      String name = "b" + idx + ".png";
      MediaFiles.write("public/" + postId + "/" + name, png(img));
      publicFiles.put(name, "image/png");
      var out = obj("type", type);
      out.put("_preview", name);
      if ("live_photo".equals(type)) {
        out.put("_poster", name);
        if (m.path("durationMs").isNumber()) out.put("durationMs", m.path("durationMs").asInt());
      }
      if ("route".equals(type) && block.path("caption").asText("").isBlank()) out.put("caption", "路线图");
      else copyCaption(block, out);
      copyTransform(block, out);
      return out;
    }

    if ("video".equals(type)) {
      String mime = m.path("mimeType").asText("video/mp4");
      String ext = mime.contains("quicktime") || mime.contains("mov") ? "mov" : "mp4";
      String name = "b" + idx + "." + ext;
      MediaFiles.write("public/" + postId + "/" + name, raw);
      publicFiles.put(name, mime);
      String posterName = "b" + idx + "-poster.png";
      MediaFiles.write("public/" + postId + "/" + posterName, png(posterImage()));
      publicFiles.put(posterName, "image/png");
      var out = obj("type", "video");
      out.put("_preview", name);
      out.put("_poster", posterName);
      if (m.path("durationMs").isNumber()) out.put("durationMs", m.path("durationMs").asInt());
      copyCaption(block, out);
      copyTransform(block, out);
      return out;
    }

    // audio
    String mime = m.path("mimeType").asText("audio/mpeg");
    String ext = mime.contains("wav") ? "wav" : mime.contains("mp4") || mime.contains("m4a") ? "m4a" : "mp3";
    String name = "b" + idx + "." + ext;
    MediaFiles.write("public/" + postId + "/" + name, raw);
    publicFiles.put(name, mime);
    var out = obj("type", "audio");
    out.put("_preview", name);
    if (m.path("durationMs").isNumber()) out.put("durationMs", m.path("durationMs").asInt());
    if (m.path("waveform").isArray()) {
      var wave = new ArrayNode(JSON.getNodeFactory());
      for (var w : m.path("waveform")) if (w.isNumber()) wave.add(w.asDouble());
      if (!wave.isEmpty()) out.set("waveform", wave);
    }
    copyCaption(block, out);
    copyTransform(block, out);
    return out;
  }

  private static void copyCaption(JsonNode block, ObjectNode out) {
    String caption = block.path("caption").asText("").trim();
    if (!caption.isEmpty()) out.put("caption", caption);
  }

  private static void copyTransform(JsonNode block, ObjectNode out) {
    var t = block.path("transform");
    if (!t.isObject()) return;
    var outT = obj();
    for (String key : List.of("x", "y", "scale", "rotation")) {
      if (t.path(key).isNumber()) outT.set(key, t.get(key));
    }
    if (outT.size() == 4) out.set("transform", outT);
  }

  // ------------------------------------------------------------------ feed / detail / media view
  public Object feed() {
    String sort = c.params.getOrDefault("sort", "recommended");
    if ("recommend".equals(sort)) sort = "recommended";
    check(Set.of("recommended", "latest", "favorites").contains(sort), 10001);
    int pageNum = Integer.parseInt(c.params.getOrDefault("pageNum", "1"));
    int pageSize = Integer.parseInt(c.params.getOrDefault("pageSize", "10"));
    List<ObjectNode> all = new ArrayList<>();
    for (String body : c.db.posts().listPublicPosts()) all.add(parse(body));
    if ("favorites".equals(sort)) {
      check("user".equals(c.role), 40005);
      Set<String> favoriteIds = new HashSet<>(c.db.favoritePostIds(c.user));
      all.removeIf(post -> !favoriteIds.contains(post.path("postId").asText()));
    }
    Comparator<ObjectNode> latestOrder = (a, b) -> {
      int c1 = Long.compare(b.path("publishedAt").asLong(), a.path("publishedAt").asLong());
      if (c1 != 0) return c1;
      return b.path("postId").asText().compareTo(a.path("postId").asText());
    };
    if ("latest".equals(sort) || "favorites".equals(sort)) {
      all.sort(latestOrder);
    } else {
      all.sort((a, b) -> {
        long sa = a.path("likes").asLong() * 2L + a.path("favorites").asLong() * 3L;
        long sb = b.path("likes").asLong() * 2L + b.path("favorites").asLong() * 3L;
        int c1 = Long.compare(sb, sa);
        return c1 != 0 ? c1 : latestOrder.compare(a, b);
      });
    }
    int total = all.size();
    int pages = (total + pageSize - 1) / pageSize;
    int start = (int) Math.min(total, (long) (pageNum - 1) * pageSize);
    int end = Math.min(total, start + pageSize);
    long expires = now() + PUBLIC_URL_TTL;
    var list = new ArrayNode(JSON.getNodeFactory());
    for (int i = start; i < end; i++) list.add(viewCard(all.get(i), expires));
    return obj(
      "list", list,
      "total", total,
      "pageNum", pageNum,
      "pageSize", pageSize,
      "pages", pages
    );
  }

  public Object postDetail() {
    String postId = p("postId");
    String raw = c.db.posts().findPublicBody(postId);
    check(raw != null, 71003);
    return viewPost(parse(raw), now() + PUBLIC_URL_TTL);
  }

  private ObjectNode viewerReaction(String postId) {
    if (c.user == null || c.user.isBlank()) return obj();
    var r = c.find("reaction", postId);
    return r == null ? obj() : r;
  }

  private ObjectNode viewCard(ObjectNode post, long expires) {
    var react = viewerReaction(post.path("postId").asText());
    return obj(
      "postId", post.path("postId").asText(),
      "title", post.path("title").asText(),
      "cover", publicUrl(post, expires, post.path("coverFile").asText()),
      "author", post.path("author").asText(),
      "pageCount", Math.max(1, post.path("pageCount").asInt(1)),
      "publishedAt", post.path("publishedAt").asLong(),
      "visibility", "public",
      "likes", Math.max(0, post.path("likes").asInt(0)),
      "favorites", Math.max(0, post.path("favorites").asInt(0)),
      "liked", react.path("liked").asBoolean(false),
      "favorited", react.path("favorited").asBoolean(false),
      "followed", false,
      "mine", c.user.equals(post.path("authorAccountId").asText("")),
      "blockCount", post.path("blocks").size()
    );
  }

  private ObjectNode viewPost(ObjectNode post, long expires) {
    var out = viewCard(post, expires);
    var tpl = post.path("template");
    out.set("template", tpl.isObject() ? tpl.deepCopy() : template());
    var blocks = new ArrayNode(JSON.getNodeFactory());
    for (var rawBlock : post.path("blocks")) blocks.add(viewBlock(post, rawBlock, expires));
    out.set("blocks", blocks);
    out.put("shareUrl", MediaFiles.base() + "/community/posts/" + post.path("postId").asText());
    out.put("expireAt", expires);
    return out;
  }

  private ObjectNode viewBlock(ObjectNode post, JsonNode rawBlock, long expires) {
    var out = obj("type", rawBlock.path("type").asText());
    if (rawBlock.path("runs").isArray()) out.set("runs", rawBlock.get("runs").deepCopy());
    if (rawBlock.hasNonNull("caption")) out.put("caption", rawBlock.path("caption").asText());
    if (rawBlock.path("durationMs").isNumber()) out.put("durationMs", rawBlock.path("durationMs").asInt());
    if (rawBlock.path("waveform").isArray()) out.set("waveform", rawBlock.get("waveform").deepCopy());
    if (rawBlock.path("transform").isObject()) out.set("transform", rawBlock.get("transform").deepCopy());
    if (rawBlock.hasNonNull("_preview")) {
      out.put("previewUrl", publicUrl(post, expires, rawBlock.path("_preview").asText()));
    }
    if (rawBlock.hasNonNull("_poster")) {
      out.put("posterUrl", publicUrl(post, expires, rawBlock.path("_poster").asText()));
    }
    return out;
  }

  private static String publicUrl(ObjectNode post, long expires, String fileName) {
    return (
      MediaFiles.base() +
      "/media/public/" +
      post.path("postId").asText() +
      "/" +
      fileName +
      "?token=" +
      post.path("publicToken").asText() +
      "&expires=" +
      expires
    );
  }

  // ------------------------------------------------------------------ reactions / reports
  private ObjectNode rawPublicPost() {
    var rows = c.db.posts().lockPublic(p("postId"));
    check(rows.size() == 1, 71003);
    return parse(rows.get(0));
  }

  public Object reaction() {
    String postId = p("postId");
    var post = rawPublicPost();
    var old = c.find("reaction", postId);
    if (old == null) old = obj();
    for (String key : List.of("liked", "favorited")) {
      String count = key.equals("liked") ? "likes" : "favorites";
      post.put(
        count,
        Math.max(
          0,
          post.path(count).asInt() +
            (b.path(key).asBoolean() ? 1 : 0) -
            (old.path(key).asBoolean() ? 1 : 0)
        )
      );
    }
    c.db.posts().updatePublic(postId, post.toString());
    c.put("reaction", postId, "", b);
    return viewPost(post, now() + PUBLIC_URL_TTL);
  }

  public Object flagPost() {
    rawPublicPost();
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

  // ------------------------------------------------------------------ generated public artwork
  private static byte[] png(BufferedImage img) {
    try (var bos = new ByteArrayOutputStream()) {
      ImageIO.write(img, "png", bos);
      return bos.toByteArray();
    } catch (java.io.IOException e) {
      throw new Fault(71002);
    }
  }

  private static BufferedImage posterImage() {
    int w = 1280, h = 720;
    var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = img.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setPaint(new GradientPaint(0, 0, new Color(0x1C, 0x38, 0x4B), w, h, new Color(0x39, 0x7C, 0x86)));
    g.fillRect(0, 0, w, h);
    g.setColor(new Color(0xF7, 0xE7, 0xB8));
    g.fillOval(920, 95, 170, 170);
    g.setColor(new Color(255, 255, 255, 215));
    g.fill(new Polygon(new int[] { 540, 540, 770 }, new int[] { 245, 475, 360 }, 3));
    g.dispose();
    return img;
  }

  private static BufferedImage defaultCover() {
    int w = 1080, h = 720;
    var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = img.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setPaint(new GradientPaint(0, 0, new Color(0x2B, 0x5C, 0x8A), w, h, new Color(0x8D, 0xC7, 0xD3)));
    g.fillRect(0, 0, w, h);
    g.setColor(new Color(0xFB, 0xF3, 0xDE));
    g.fillOval(120, 105, 240, 240);
    g.setColor(new Color(255, 255, 255, 110));
    g.fillOval(520, 340, 420, 220);
    g.fillOval(680, 395, 380, 180);
    g.setColor(new Color(0x21, 0x45, 0x63));
    g.fillOval(310, 430, 300, 160);
    g.setColor(new Color(255, 255, 255, 180));
    g.fillOval(450, 465, 32, 24);
    g.dispose();
    return img;
  }
}
