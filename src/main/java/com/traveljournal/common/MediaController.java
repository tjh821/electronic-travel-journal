package com.traveljournal.common;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.persistence.DocumentRow;
import com.traveljournal.common.persistence.JournalStore;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

/** Serves short-lived private media, route previews and export files. */
@RestController
public class MediaController {

  private final JournalStore db;

  public MediaController(JournalStore db) {
    this.db = db;
  }

  private ObjectNode ownedBody(String table, String owner, String id) {
    @SuppressWarnings("unchecked")
    var mapper = (com.traveljournal.common.persistence.DocumentMapper<DocumentRow>) (Object) db.documents(table);
    var row = mapper.findOwned(owner, id);
    if (row == null) return null;
    return parse(row.body);
  }

  private static void fail(HttpServletResponse response, int status, int code) throws IOException {
    response.setStatus(status);
    response.setContentType("application/json;charset=UTF-8");
    response.getWriter().write(obj("code", code, "message", "请求失败", "data", null).toString());
  }

  private static void send(HttpServletResponse response, byte[] bytes, String mime, String name) throws IOException {
    response.setStatus(200);
    response.setContentType(mime == null || mime.isBlank() ? "application/octet-stream" : mime);
    response.setHeader("Cache-Control", "no-store");
    response.setHeader("Content-Length", String.valueOf(bytes.length));
    if (name != null) {
      String enc = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
      response.setHeader("Content-Disposition", "attachment; filename=\"export\"; filename*=UTF-8''" + enc);
    }
    response.getOutputStream().write(bytes);
  }

  /** 9.3 short-lived material link. */
  @GetMapping("/media/{materialId}")
  public void material(
    @PathVariable String materialId,
    @RequestParam("owner") String owner, @RequestParam("token") String token,
    @RequestParam(value = "expires", required = false) Long expires,
    HttpServletResponse response
  ) throws IOException {
    var m = ownedBody("material", owner, materialId);
    if (m == null || !token.equals(m.path("accessToken").asText())) { voidFail(response, 404, 53007); return; }
    long exp = m.path("expireAt").asLong();
    if (exp <= now() || (expires != null && expires > exp)) { voidFail(response, 410, 53007); return; }
    String rel = m.path("filePath").asText("");
    if (rel.isEmpty() || !MediaFiles.exists(rel)) { voidFail(response, 404, 53007); return; }
    send(response, MediaFiles.read(rel), m.path("mimeType").asText(), null);
  }

  /** 21.5 route preview PNG. */
  @GetMapping("/media/previews/{previewId}")
  public void preview(
    @PathVariable String previewId,
    @RequestParam("owner") String owner, @RequestParam("token") String token,
    @RequestParam(value = "expires", required = false) Long expires,
    HttpServletResponse response
  ) throws IOException {
    var p = ownedBody("preview", owner, previewId);
    if (p == null || !token.equals(p.path("accessToken").asText())) { voidFail(response, 404, 71004); return; }
    if (p.path("expireAt").asLong() <= now()) { voidFail(response, 410, 71004); return; }
    String rel = p.path("filePath").asText("");
    if (rel.isEmpty() || !MediaFiles.exists(rel)) { voidFail(response, 404, 71004); return; }
    send(response, MediaFiles.read(rel), "image/png", null);
  }

  /** Short-lived media copied for a published community snapshot. */
  @GetMapping("/media/public/{postId}/{name}")
  public void publicMedia(
    @PathVariable String postId, @PathVariable String name,
    @RequestParam("token") String token,
    @RequestParam(value = "expires", required = false) Long expires,
    HttpServletResponse response
  ) throws IOException {
    String raw = db.posts().findPublicBody(postId);
    if (raw == null) { voidFail(response, 404, 71003); return; }
    var post = parse(raw);
    if (!token.equals(post.path("publicToken").asText())) { voidFail(response, 404, 71004); return; }
    if (expires == null || expires <= now()) { voidFail(response, 410, 71004); return; }
    if (!name.matches("[A-Za-z0-9._-]+") || !post.path("publicFiles").has(name)) {
      voidFail(response, 404, 71004); return;
    }
    String rel = "public/" + postId + "/" + name;
    if (!MediaFiles.exists(rel)) { voidFail(response, 404, 71004); return; }
    send(response, MediaFiles.read(rel), post.path("publicFiles").path(name).asText(), null);
  }

  /** Export download links produced by share-packages. */
  @GetMapping("/media/exports/{taskId}/{index}")
  public void export(
    @PathVariable String taskId, @PathVariable int index,
    @RequestParam("owner") String owner, @RequestParam("token") String token,
    @RequestParam(value = "expires", required = false) Long expires,
    HttpServletResponse response
  ) throws IOException {
    var t = ownedBody("task", owner, taskId);
    if (t == null || !token.equals(t.path("packageToken").asText())) { voidFail(response, 404, 71004); return; }
    if (t.path("packageExpireAt").asLong() <= now()) { voidFail(response, 410, 71004); return; }
    var files = t.path("packageFiles");
    if (index < 0 || index >= files.size()) { voidFail(response, 404, 71004); return; }
    var f = files.get(index);
    String rel = f.path("path").asText("");
    if (rel.isEmpty() || !MediaFiles.exists(rel)) { voidFail(response, 404, 71004); return; }
    send(response, MediaFiles.read(rel), f.path("mimeType").asText(), f.path("name").asText("download"));
  }

  private static void voidFail(HttpServletResponse response, int status, int code) throws IOException {
    fail(response, status, code);
  }
}
