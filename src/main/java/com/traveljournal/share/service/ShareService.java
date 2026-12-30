package com.traveljournal.share.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

/** B5 share packages (23.2): real PNG / PDF / ZIP exports rendered locally and stored privately. */
public class ShareService extends Base {

  private static final int W = 1080, PAD_X = 72, CONTENT_W = W - 2 * PAD_X;

  public ShareService(Data c) {
    super(c);
  }

  /** 23.2 enqueue a package job for the confirmed journal version. */
  public Object makeShare() {
    var journal = c.get("journal", s("journalId"));
    check(journal.path("version").asInt() == b.path("version").asInt(), 70002);
    String format = s("format");
    check(Set.of("long_image", "pdf", "xiaohongshu", "archive").contains(format), 70003);
    String tId = journal.path("tripId").asText();
    var input = obj(
      "journalId", s("journalId"), "version", b.path("version").asInt(),
      "format", format, "includeArchive", b.path("includeArchive").asBoolean()
    );
    return taskAck(enqueue("package", tId, input));
  }

  private static String failureMessage(int code) {
    return switch (code) {
      case 70007 -> "手帐不存在";
      case 70002 -> "手帐版本冲突";
      case 70003 -> "导出参数有误";
      case 70004 -> "导出渲染失败";
      case 70011 -> "任务已取消";
      default -> "导出生成失败";
    };
  }

  /** Worker entry executed by JobHandlers for taskType=package. */
  public void processPackage(String taskId) {
    var snapshot = c.find("task", taskId);
    if (snapshot == null || !"queued".equals(snapshot.path("status").asText())) return;
    var t = snapshot.deepCopy();
    String tId = t.path("tripId").asText();
    boolean albumTask = false;
    try {
      var input = t.path("input");
      String format = input.path("format").asText();
      boolean album = input.path("album").asBoolean(false) || "album_png".equals(format);
      albumTask = album;
      ObjectNode journal;
      if (album && input.path("journalSnapshot").isObject()) {
        journal = (ObjectNode) input.path("journalSnapshot").deepCopy();
        check(journal.path("version").asInt() == input.path("version").asInt(), 70002);
      } else {
        var found = c.find("journal", input.path("journalId").asText());
        check(found != null, 70007);
        check(found.path("version").asInt() == input.path("version").asInt(), 70002);
        journal = found;
      }
      check(!album || (journal.path("blocks").isArray() && !journal.path("blocks").isEmpty()), 70003);
      boolean includeArchive = input.path("includeArchive").asBoolean();
      if (!album) check(Set.of("long_image", "pdf", "xiaohongshu", "archive").contains(format), 70003);
      String summary = summary(journal);
      String safe = safeName(journal.path("title").asText("旅行手帐"));
      String relDir = "exports/" + taskId;
      long exp = now() + 3600;
      String token = id() + id();
      List<ObjectNode> stored = new ArrayList<>();
      var filesOut = new ArrayNode(JSON.getNodeFactory());
      int[] index = { 0 };

      java.util.function.BiConsumer<String, byte[]> put = (name, bytes) -> {
        int i = index[0]++;
        String rel = relDir + "/" + i + ".bin";
        MediaFiles.write(rel, bytes);
        stored.add(obj("name", name, "mimeType", mimeFor(name), "size", (long) bytes.length, "path", rel));
        String url = MediaFiles.base() + "/media/exports/" + taskId + "/" + i + "?owner=" + c.user + "&token=" + token + "&expires=" + exp;
        filesOut.add(obj("name", name, "mimeType", mimeFor(name), "size", (long) bytes.length, "url", url, "expireAt", exp));
      };

      if (album) {
        List<BufferedImage> pages = renderAlbumPages(journal);
        for (int i = 0; i < pages.size(); i++) {
          put.accept(String.format(Locale.US, "手帐-%s-%02d.png", safe, i + 1), toPng(pages.get(i)));
        }
      } else {
        BufferedImage longImg = null;
        if (!"archive".equals(format)) longImg = renderLongImage(journal);
        switch (format) {
          case "long_image" -> put.accept("手帐-" + safe + ".png", toPng(longImg));
          case "pdf" -> put.accept("手帐-" + safe + ".pdf", toPdf(longImg));
          case "xiaohongshu" -> put.accept("小红书图文-" + safe + ".zip", xhsZip(longImg, journal));
          case "archive" -> put.accept("档案-" + safe + ".zip", archiveZip(journal, summary));
          default -> throw new Fault(70003);
        }
        if (includeArchive && !"archive".equals(format)) {
          put.accept("档案-" + safe + ".zip", archiveZip(journal, summary));
        }
      }
      t.set("packageFiles", JSON.valueToTree(stored));
      t.put("packageToken", token).put("packageExpireAt", exp);
      t.set("result", obj("packageResult", obj("format", format, "summary", summary, "files", filesOut)));
      t.put("status", "succeeded").put("progress", 100)
        .putNull("errorCode").putNull("errorMessage").putNull("retryAfterSec")
        .put("updatedAt", now());
    } catch (Fault f) {
      if (albumTask) {
        int code = switch (f.code) { case 70002, 70007, 70004 -> f.code; default -> 70004; };
        fail(t, code, failureMessage(code));
      } else {
        fail(t, f.code, failureMessage(f.code));
      }
    } catch (Exception e) {
      org.slf4j.LoggerFactory.getLogger(ShareService.class).warn("package job failed", e);
      if (albumTask) fail(t, 70004, failureMessage(70004));
      else fail(t, 70003, failureMessage(70003));
    }
    // 渲染与 OSS 上传都在锁外完成后，才进短事务重读任务并提交；已取消的任务丢弃结果。
    boolean ok = "succeeded".equals(t.path("status").asText());
    AccountTx.run(c.user, () -> {
      var cur = c.find("task", taskId);
      if (cur == null || !"queued".equals(cur.path("status").asText())) return;
      if (ok) {
        cur.set("packageFiles", t.path("packageFiles").deepCopy());
        cur.put("packageToken", t.path("packageToken").asText());
        cur.put("packageExpireAt", t.path("packageExpireAt").asLong());
        cur.set("result", t.path("result").deepCopy());
        cur.put("status", "succeeded").put("progress", 100)
          .putNull("errorCode").putNull("errorMessage");
      } else {
        cur.put("status", "failed").put("progress", 0)
          .put("errorCode", t.path("errorCode").asInt())
          .put("errorMessage", t.path("errorMessage").asText())
          .putNull("result");
      }
      cur.putNull("retryAfterSec").put("updatedAt", t.path("updatedAt").asLong(now()));
      c.put("task", taskId, tId, cur);
    });
  }

  private void fail(ObjectNode t, int code, String message) {
    t.put("status", "failed").put("progress", 0).put("errorCode", code).put("errorMessage", message)
      .putNull("retryAfterSec").putNull("result").put("updatedAt", now());
  }

  private static String mimeFor(String name) {
    if (name.endsWith(".png")) return "image/png";
    if (name.endsWith(".pdf")) return "application/pdf";
    if (name.endsWith(".zip")) return "application/zip";
    return "application/octet-stream";
  }

  private static String safeName(String title) {
    String s = title == null ? "" : title.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", "_").trim();
    if (s.isEmpty()) s = "旅行手帐";
    return s.length() > 24 ? s.substring(0, 24) : s;
  }

  private static String joinRuns(JsonNode block) {
    StringBuilder sb = new StringBuilder();
    for (var r : block.path("runs")) sb.append(r.path("text").asText(""));
    return sb.toString();
  }

  /** Copyable text summary built only from text blocks. */
  private static String summary(ObjectNode journal) {
    StringBuilder sb = new StringBuilder();
    String title = journal.path("title").asText("旅行手帐");
    sb.append(title);
    for (var block : journal.path("blocks")) {
      String type = block.path("type").asText();
      if (Set.of("title", "text", "itinerary", "observation", "expense").contains(type)) {
        String text = joinRuns(block).trim();
        if (text.isEmpty()) continue;
        if (sb.length() > 0) sb.append("\n\n");
        sb.append(text);
      }
    }
    return sb.toString();
  }

  // ------------------------------------------------------------------ long image layout
  private static final class Op {
    int kind; // 0 text, 1 image, 2 placeholder
    int y, lineH, padBottom;
    Font font;
    Color color;
    List<String> lines;
    int x, w, h;
    BufferedImage img;
  }

  private static Font font(int style, int size) {
    Font f = new Font("Microsoft YaHei", style, size);
    if (!f.canDisplay('中')) f = new Font("SimHei", style, size);
    if (!f.canDisplay('中')) f = new Font(Font.SANS_SERIF, style, size);
    return f;
  }

  private static List<String> wrap(Graphics2D g, String text, Font f, int maxW) {
    FontMetrics fm = g.getFontMetrics(f);
    List<String> out = new ArrayList<>();
    for (String para : text.split("\n", -1)) {
      if (para.isEmpty()) { out.add(""); continue; }
      StringBuilder cur = new StringBuilder();
      int lastCp = -1, cp;
      for (int i = 0; i < para.length(); i += Character.charCount(cp)) {
        cp = para.codePointAt(i);
        String candidate = cur.toString() + new String(Character.toChars(cp));
        if (fm.stringWidth(candidate) > maxW && cur.length() > 0) {
          out.add(cur.toString());
          cur.setLength(0);
        }
        cur.appendCodePoint(cp);
      }
      if (cur.length() > 0 || out.isEmpty()) out.add(cur.toString());
    }
    return out;
  }

  private BufferedImage renderLongImage(ObjectNode journal) {
    BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
    Graphics2D sg = scratch.createGraphics();
    List<Op> ops = new ArrayList<>();
    int y = 96;

    // header title
    {
      Op op = new Op();
      op.kind = 0; op.font = font(Font.BOLD, 56); op.color = new Color(0x26, 0x33, 0x44);
      op.lineH = 80; op.lines = wrap(sg, journal.path("title").asText("旅行手帐"), op.font, CONTENT_W);
      op.y = y; y += op.lines.size() * op.lineH + 20; op.padBottom = 0;
      ops.add(op);
      Op meta = new Op();
      meta.kind = 0; meta.font = font(Font.PLAIN, 26); meta.color = new Color(0x88, 0x7A, 0x6A);
      meta.lineH = 40; meta.lines = List.of("AI 旅行手帐 · 旅行记录");
      meta.y = y; y += meta.lineH + 30; meta.padBottom = 0;
      ops.add(meta);
    }

    for (var block : journal.path("blocks")) {
      String type = block.path("type").asText();
      if (Set.of("title", "text", "itinerary", "observation", "expense").contains(type)) {
        String text = joinRuns(block).trim();
        if (text.isEmpty()) continue;
        Op op = new Op();
        op.kind = 0;
        op.color = new Color(0x33, 0x33, 0x33);
        if ("title".equals(type)) { op.font = font(Font.BOLD, 44); op.lineH = 64; op.color = new Color(0x26, 0x33, 0x44); }
        else if ("expense".equals(type)) { op.font = font(Font.PLAIN, 30); op.lineH = 48; op.color = new Color(0x7A, 0x5A, 0x2E); text = "消费记录 · " + text; }
        else if ("itinerary".equals(type)) { op.font = font(Font.PLAIN, 30); op.lineH = 48; op.color = new Color(0x1F, 0x5F, 0x7A); text = "行程 · " + text; }
        else { op.font = font(Font.PLAIN, 30); op.lineH = 48; }
        op.lines = wrap(sg, text, op.font, CONTENT_W);
        op.y = y; y += op.lines.size() * op.lineH + 24;
        ops.add(op);
        continue;
      }
      String materialId = block.path("materialId").asText("");
      var m = materialId.isEmpty() ? null : c.find("material", materialId);
      boolean isVisual = Set.of("image", "route", "live_photo").contains(type);
      if (isVisual) {
        BufferedImage img = null;
        if (m != null && m.hasNonNull("filePath")) {
          String rel = m.path("filePath").asText("");
          if (!rel.isEmpty() && MediaFiles.exists(rel)) {
            try (var in = new java.io.ByteArrayInputStream(MediaFiles.read(rel))) {
              img = ImageIO.read(in);
            } catch (Exception ignored) {}
          }
        }
        if (img != null && img.getWidth() > 0 && img.getHeight() > 0) {
          double scale = Math.min(CONTENT_W / (double) img.getWidth(), 900.0 / img.getHeight());
          Op op = new Op();
          op.kind = 1; op.img = img;
          op.w = (int) Math.round(img.getWidth() * scale);
          op.h = (int) Math.round(img.getHeight() * scale);
          op.x = PAD_X + (CONTENT_W - op.w) / 2;
          op.y = y; y += op.h + 26;
          ops.add(op);
        } else {
          Op op = placeholder(sg, type, "图片素材暂不可用，已跳过显示", y);
          ops.add(op); y += op.h + 22;
        }
      } else if ("video".equals(type) || "audio".equals(type)) {
        String caption = block.path("caption").asText("").trim();
        String label = "video".equals(type) ? "视频" : "音频";
        String line = label + (caption.isEmpty() ? "" : "：" + caption) + " · 静态长图不播放，原件可在档案包中下载";
        Op op = placeholder(sg, type, line, y);
        ops.add(op); y += op.h + 22;
      }
    }
    int totalH = Math.max(y + 80, 400);
    BufferedImage out = new BufferedImage(W, totalH, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = out.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setColor(new Color(0xFB, 0xF8, 0xF2));
    g.fillRect(0, 0, W, totalH);
    for (var op : ops) {
      if (op.kind == 0) {
        g.setFont(op.font);
        g.setColor(op.color);
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < op.lines.size(); i++) g.drawString(op.lines.get(i), PAD_X, op.y + fm.getAscent() + i * op.lineH);
      } else if (op.kind == 1) {
        g.drawImage(op.img, op.x, op.y, op.w, op.h, null);
      } else {
        g.setColor(new Color(0xEF, 0xE9, 0xDE));
        g.fill(new RoundRectangle2D.Double(PAD_X, op.y, CONTENT_W, op.h, 24, 24));
        g.setFont(op.font);
        g.setColor(new Color(0x6B, 0x5D, 0x4E));
        FontMetrics fm = g.getFontMetrics();
        int textTop = op.y + (op.h - op.lines.size() * op.lineH) / 2;
        for (int i = 0; i < op.lines.size(); i++) g.drawString(op.lines.get(i), PAD_X + 28, textTop + fm.getAscent() + i * op.lineH);
      }
    }
    g.dispose();
    sg.dispose();
    return out;
  }

  // ------------------------------------------------------------------ album export (content-block pagination)
  private static final int ALBUM_MAX_PAGE_H = 2400;

  /** Number of static PNG pages used by both album export and the public snapshot. */
  public int albumPageCount(ObjectNode journal) {
    return renderAlbumPages(journal).size();
  }

  /**
   * Album pages split only at content-block boundaries. Page one carries the title header; a
   * single block taller than the target height stays whole on its own page.
   */
  private List<BufferedImage> renderAlbumPages(ObjectNode journal) {
    BufferedImage scratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
    Graphics2D sg = scratch.createGraphics();
    List<BufferedImage> pages = new ArrayList<>();
    List<Op> ops = new ArrayList<>();
    int y = albumHeader(sg, journal, 96, ops);
    boolean hasBlock = false;
    for (var block : journal.path("blocks")) {
      List<Op> blockOps = new ArrayList<>();
      int end = layoutAlbumBlock(sg, block, y, blockOps);
      if (blockOps.isEmpty()) continue;
      if (hasBlock && end + 80 > ALBUM_MAX_PAGE_H) {
        pages.add(renderAlbumOps(ops, Math.max(y + 80, 400)));
        ops = new ArrayList<>();
        y = 96;
        blockOps = new ArrayList<>();
        end = layoutAlbumBlock(sg, block, y, blockOps);
      }
      ops.addAll(blockOps);
      y = end;
      hasBlock = true;
    }
    if (!ops.isEmpty()) pages.add(renderAlbumOps(ops, Math.max(y + 80, 400)));
    sg.dispose();
    if (pages.isEmpty()) pages.add(renderAlbumOps(new ArrayList<>(), 400));
    return pages;
  }

  private int albumHeader(Graphics2D sg, ObjectNode journal, int y, List<Op> ops) {
    Op op = new Op();
    op.kind = 0; op.font = font(Font.BOLD, 56); op.color = new Color(0x26, 0x33, 0x44);
    op.lineH = 80; op.lines = wrap(sg, journal.path("title").asText("旅行手帐"), op.font, CONTENT_W);
    op.y = y; y += op.lines.size() * op.lineH + 20;
    ops.add(op);
    Op meta = new Op();
    meta.kind = 0; meta.font = font(Font.PLAIN, 26); meta.color = new Color(0x88, 0x7A, 0x6A);
    meta.lineH = 40; meta.lines = List.of("AI 旅行手帐 · 旅行记录");
    meta.y = y; y += meta.lineH + 30;
    ops.add(meta);
    return y;
  }

  private int layoutAlbumBlock(Graphics2D sg, JsonNode block, int y, List<Op> ops) {
    String type = block.path("type").asText();
    if (Set.of("title", "text", "itinerary", "observation", "expense").contains(type)) {
      String text = joinRuns(block).trim();
      if (text.isEmpty()) return y;
      Op op = new Op();
      op.kind = 0;
      op.color = new Color(0x33, 0x33, 0x33);
      if ("title".equals(type)) { op.font = font(Font.BOLD, 44); op.lineH = 64; op.color = new Color(0x26, 0x33, 0x44); }
      else if ("expense".equals(type)) { op.font = font(Font.PLAIN, 30); op.lineH = 48; op.color = new Color(0x7A, 0x5A, 0x2E); text = "消费记录 · " + text; }
      else if ("itinerary".equals(type)) { op.font = font(Font.PLAIN, 30); op.lineH = 48; op.color = new Color(0x1F, 0x5F, 0x7A); text = "行程 · " + text; }
      else { op.font = font(Font.PLAIN, 30); op.lineH = 48; }
      op.lines = wrap(sg, text, op.font, CONTENT_W);
      op.y = y; y += op.lines.size() * op.lineH + 24;
      ops.add(op);
      return y;
    }
    String materialId = block.path("materialId").asText("");
    var m = materialId.isEmpty() ? null : c.find("material", materialId);
    if (Set.of("image", "route", "live_photo").contains(type)) {
      BufferedImage img = null;
      if (m != null && m.hasNonNull("filePath")) {
        String rel = m.path("filePath").asText("");
        if (!rel.isEmpty() && MediaFiles.exists(rel)) {
          try (var in = new java.io.ByteArrayInputStream(MediaFiles.read(rel))) {
            img = ImageIO.read(in);
          } catch (Exception ignored) {}
        }
      }
      if (img != null && img.getWidth() > 0 && img.getHeight() > 0) {
        double scale = Math.min(CONTENT_W / (double) img.getWidth(), 900.0 / img.getHeight());
        Op op = new Op();
        op.kind = 1; op.img = img;
        op.w = (int) Math.round(img.getWidth() * scale);
        op.h = (int) Math.round(img.getHeight() * scale);
        op.x = PAD_X + (CONTENT_W - op.w) / 2;
        op.y = y; y += op.h + 26;
        ops.add(op);
      } else {
        Op op = placeholder(sg, type, "图片素材暂不可用，已跳过显示", y);
        ops.add(op); y += op.h + 22;
      }
    } else if ("video".equals(type) || "audio".equals(type)) {
      String caption = block.path("caption").asText("").trim();
      String label = "video".equals(type) ? "视频" : "音频";
      String line = label + (caption.isEmpty() ? "" : "：" + caption) + " · 静态图片不播放，原件可在档案包中下载";
      Op op = placeholder(sg, type, line, y);
      ops.add(op); y += op.h + 22;
    }
    return y;
  }

  private BufferedImage renderAlbumOps(List<Op> ops, int totalH) {
    BufferedImage out = new BufferedImage(W, totalH, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = out.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setColor(new Color(0xFB, 0xF8, 0xF2));
    g.fillRect(0, 0, W, totalH);
    for (var op : ops) {
      if (op.kind == 0) {
        g.setFont(op.font);
        g.setColor(op.color);
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < op.lines.size(); i++) g.drawString(op.lines.get(i), PAD_X, op.y + fm.getAscent() + i * op.lineH);
      } else if (op.kind == 1) {
        g.drawImage(op.img, op.x, op.y, op.w, op.h, null);
      } else {
        g.setColor(new Color(0xEF, 0xE9, 0xDE));
        g.fill(new RoundRectangle2D.Double(PAD_X, op.y, CONTENT_W, op.h, 24, 24));
        g.setFont(op.font);
        g.setColor(new Color(0x6B, 0x5D, 0x4E));
        FontMetrics fm = g.getFontMetrics();
        int textTop = op.y + (op.h - op.lines.size() * op.lineH) / 2;
        for (int i = 0; i < op.lines.size(); i++) g.drawString(op.lines.get(i), PAD_X + 28, textTop + fm.getAscent() + i * op.lineH);
      }
    }
    g.dispose();
    return out;
  }

  private Op placeholder(Graphics2D sg, String kind, String text, int y) {
    Op op = new Op();
    op.kind = 2;
    op.font = font(Font.PLAIN, 26);
    op.color = new Color(0x6B, 0x5D, 0x4E);
    op.lineH = 40;
    op.lines = wrap(sg, text, op.font, CONTENT_W - 56);
    op.y = y;
    op.h = Math.max(100, op.lines.size() * op.lineH + 48);
    return op;
  }

  private static byte[] toPng(BufferedImage img) throws java.io.IOException {
    try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
      ImageIO.write(img, "png", bos);
      return bos.toByteArray();
    }
  }

  // ------------------------------------------------------------------ PDF (image pages)
  private static byte[] toPdf(BufferedImage longImg) throws java.io.IOException {
    int iw = longImg.getWidth(), ih = longImg.getHeight();
    double pw = 595.28, ph = 841.89, margin = 36;
    double contentW = pw - 2 * margin;
    double s = contentW / iw;
    int sliceH = (int) Math.floor((ph - 2 * margin) / s);
    List<byte[]> jpegs = new ArrayList<>();
    List<Integer> heights = new ArrayList<>();
    for (int y0 = 0; y0 < ih; y0 += sliceH) {
      int h = Math.min(sliceH, ih - y0);
      BufferedImage sub = longImg.getSubimage(0, y0, iw, h);
      BufferedImage rgb = new BufferedImage(iw, h, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = rgb.createGraphics();
      g.drawImage(sub, 0, 0, null);
      g.dispose();
      try (ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
        ImageIO.write(rgb, "jpg", bos);
        jpegs.add(bos.toByteArray());
      }
      heights.add(h);
    }
    int n = jpegs.size();
    int totalObjs = 2 + 3 * n;
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    long[] offsets = new long[totalObjs + 1];
    out.write("%PDF-1.4\n".getBytes(StandardCharsets.ISO_8859_1));
    out.write(new byte[] { '%', (byte) 0xE2, (byte) 0xE3, (byte) 0xCF, (byte) 0xD3, '\n' });
    // 1 catalog
    offsets[1] = out.size();
    write(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");
    // 2 pages
    offsets[2] = out.size();
    StringBuilder kids = new StringBuilder();
    for (int i = 0; i < n; i++) kids.append(3 + i * 3).append(" 0 R ");
    write(out, "2 0 obj\n<< /Type /Pages /Kids [ " + kids + "] /Count " + n + " >>\nendobj\n");
    for (int i = 0; i < n; i++) {
      int pageNum = 3 + i * 3, contentNum = 4 + i * 3, imgNum = 5 + i * 3;
      int ihSlice = heights.get(i);
      double hPt = ihSlice * s;
      double yBottom = ph - margin - hPt;
      offsets[pageNum] = out.size();
      write(out, pageNum + " 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + f(pw) + " " + f(ph) +
        "] /Resources << /XObject << /Im0 " + imgNum + " 0 R >> >> /Contents " + contentNum + " 0 R >>\nendobj\n");
      String content = "q\n" + f(contentW) + " 0 0 " + f(hPt) + " " + f(margin) + " " + f(yBottom) + " cm\n/Im0 Do\nQ\n";
      byte[] cb = content.getBytes(StandardCharsets.ISO_8859_1);
      offsets[contentNum] = out.size();
      write(out, contentNum + " 0 obj\n<< /Length " + cb.length + " >>\nstream\n");
      out.write(cb);
      write(out, "endstream\nendobj\n");
      byte[] jpg = jpegs.get(i);
      offsets[imgNum] = out.size();
      write(out, imgNum + " 0 obj\n<< /Type /XObject /Subtype /Image /Width " + iw + " /Height " + ihSlice +
        " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length " + jpg.length + " >>\nstream\n");
      out.write(jpg);
      write(out, "\nendstream\nendobj\n");
    }
    long xref = out.size();
    write(out, "xref\n0 " + (totalObjs + 1) + "\n0000000000 65535 f \n");
    for (int i = 1; i <= totalObjs; i++) write(out, String.format(Locale.US, "%010d 00000 n \n", offsets[i]));
    write(out, "trailer\n<< /Size " + (totalObjs + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
    return out.toByteArray();
  }

  private static String f(double v) { return String.format(Locale.US, "%.3f", v); }
  private static void write(ByteArrayOutputStream out, String s) {
    byte[] b = s.getBytes(StandardCharsets.ISO_8859_1);
    out.write(b, 0, b.length);
  }

  // ------------------------------------------------------------------ ZIP packages
  private static void zipEntry(ZipOutputStream zos, String name, byte[] bytes) throws java.io.IOException {
    zos.putNextEntry(new ZipEntry(name));
    zos.write(bytes);
    zos.closeEntry();
  }

  private byte[] xhsZip(BufferedImage longImg, ObjectNode journal) throws java.io.IOException {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    try (ZipOutputStream zos = new ZipOutputStream(bos, StandardCharsets.UTF_8)) {
      int iw = longImg.getWidth(), ih = longImg.getHeight();
      int cardH = 1440, idx = 1;
      for (int y0 = 0; y0 < ih; y0 += cardH) {
        int h = Math.min(cardH, ih - y0);
        BufferedImage card = longImg.getSubimage(0, y0, iw, h);
        zipEntry(zos, String.format(Locale.US, "图片/%02d.png", idx++), toPng(card));
      }
      StringBuilder sb = new StringBuilder();
      sb.append(journal.path("title").asText("旅行手帐")).append("\n\n");
      for (var block : journal.path("blocks")) {
        if (Set.of("text", "itinerary", "observation", "expense").contains(block.path("type").asText())) {
          String text = joinRuns(block).trim();
          if (!text.isEmpty()) sb.append(text).append("\n\n");
        }
      }
      sb.append("#旅行手帐 #旅行日记 #旅行记录\n");
      sb.append("\n（本包仅准备图片与文案，需手动发布。）\n");
      zipEntry(zos, "文案.txt", sb.toString().getBytes(StandardCharsets.UTF_8));
    }
    return bos.toByteArray();
  }

  private byte[] archiveZip(ObjectNode journal, String summary) throws java.io.IOException {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    try (ZipOutputStream zos = new ZipOutputStream(bos, StandardCharsets.UTF_8)) {
      zipEntry(zos, "journal.json", JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(journal));
      zipEntry(zos, "文案.txt", (summary + "\n").getBytes(StandardCharsets.UTF_8));
      zipEntry(zos, "说明.txt", "旅行手帐原件档案：含手帐数据与所引用素材原件。若个别原件缺失会附说明文件。\n".getBytes(StandardCharsets.UTF_8));
      Set<String> seen = new LinkedHashSet<>();
      for (var block : journal.path("blocks")) {
        String mid = block.path("materialId").asText("");
        if (mid.isEmpty() || !seen.add(mid)) continue;
        var m = c.find("material", mid);
        String rel = m == null ? "" : m.path("filePath").asText("");
        if (m != null && !rel.isEmpty() && MediaFiles.exists(rel)) {
          String ext = "";
          int dot = rel.lastIndexOf('.');
          if (dot >= 0) ext = rel.substring(dot).replaceAll("[^A-Za-z0-9.]", "");
          zipEntry(zos, "原件/" + mid + ext, MediaFiles.read(rel));
        } else {
          zipEntry(zos, "原件/" + mid + "-缺失说明.txt", "此素材原件在导出时不可用（可能已删除或未保存在本机私有存储）。\n".getBytes(StandardCharsets.UTF_8));
        }
      }
    }
    return bos.toByteArray();
  }
}
