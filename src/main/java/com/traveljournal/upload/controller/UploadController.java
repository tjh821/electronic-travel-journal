package com.traveljournal.upload.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.common.Data;
import com.traveljournal.common.persistence.JournalStore;
import com.traveljournal.upload.service.UploadService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class UploadController {

  private final Api api;
  private final JournalStore db;

  public UploadController(Api api, JournalStore db) {
    this.api = api;
    this.db = db;
  }

  /** 9.1 加载景点分组和数量 */
  @RequestMapping(
    path = "/trips/{tripId}/materials/groups",
    method = RequestMethod.GET
  )
  public Object materialGroups(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("materialGroups", request, path, body, c ->
      new UploadService(c).materialGroups()
    );
  }

  /** 9.2 分页加载景点素材 */
  @RequestMapping(
    path = "/trips/{tripId}/materials",
    method = RequestMethod.GET
  )
  public Object listMaterials(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("listMaterials", request, path, body, c ->
      new UploadService(c).listMaterials()
    );
  }

  /** 9.4 调整素材归类 */
  @RequestMapping(path = "/materials/{id}", method = RequestMethod.PATCH)
  public Object tagMaterial(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("tagMaterial", request, path, body, c ->
      new UploadService(c).tagMaterial()
    );
  }

  /** 9.6 检查素材引用 */
  @RequestMapping(
    path = "/materials/{id}/references",
    method = RequestMethod.GET
  )
  public Object getUses(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getUses", request, path, body, c ->
      new UploadService(c).getUses()
    );
  }

  /** 10.1 查询生图风格 */
  @RequestMapping(path = "/ai/images/styles", method = RequestMethod.GET)
  public Object getImageStyles(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getImageStyles", request, path, body, c ->
      new UploadService(c).getImageStyles()
    );
  }

  /** 8.1 申请直传或恢复上传 */
  @RequestMapping(path = "/material-uploads", method = RequestMethod.POST)
  public Object getUploadTicket(
    HttpServletRequest request, @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getUploadTicket", request, path, body, c -> new UploadService(c).getUploadTicket());
  }

  /** 8.2 确认上传并登记素材 */
  @RequestMapping(path = "/material-uploads/complete", method = RequestMethod.POST)
  public Object confirmUpload(
    HttpServletRequest request, @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("confirmUpload", request, path, body, c -> new UploadService(c).confirmUpload());
  }

  /** 8.3 恢复上传进度 */
  @RequestMapping(path = "/material-uploads/{uploadId}", method = RequestMethod.GET)
  public Object getUploadState(
    HttpServletRequest request, @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getUploadState", request, path, body, c -> new UploadService(c).getUploadState());
  }

  /** 9.3 获取素材预览地址 */
  @RequestMapping(path = "/materials/{id}", method = RequestMethod.GET)
  public Object getMaterial(
    HttpServletRequest request, @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getMaterial", request, path, body, c -> new UploadService(c).getMaterial());
  }

  /** 9.5 合并实况照片 */
  @RequestMapping(path = "/trips/{tripId}/live-photos", method = RequestMethod.POST)
  public Object pairLive(
    HttpServletRequest request, @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("pairLive", request, path, body, c -> new UploadService(c).pairLive());
  }

  /** 9.7 确认删除素材 */
  @RequestMapping(path = "/materials/{id}", method = RequestMethod.DELETE)
  public Object removeMaterial(
    HttpServletRequest request, @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("removeMaterial", request, path, body, c -> new UploadService(c).removeMaterial());
  }

  /** 10.2 提交生图 */
  @RequestMapping(path = "/ai/images/generate", method = RequestMethod.POST)
  public Object generateImage(
    HttpServletRequest request, @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("generateImage", request, path, body, c -> new UploadService(c).generateImage());
  }

  /** Real resumable chunk receiver (signed URL, outside the JSON envelope). */
  @RequestMapping(path = "/material-uploads/{uploadId}/parts/{n}", method = RequestMethod.PUT)
  public void putPart(
    @PathVariable String uploadId, @PathVariable int n,
    @RequestParam("owner") String owner, @RequestParam("token") String token,
    HttpServletRequest request, HttpServletResponse response
  ) throws IOException {
    @SuppressWarnings("unchecked")
    var mapper = (com.traveljournal.common.persistence.DocumentMapper<com.traveljournal.common.persistence.DocumentRow>) (Object) db.documents("upload");
    var row = mapper.findOwned(owner, uploadId);
    Data.check(row != null, 53003);
    var up = Data.parse(row.body);
    Data.check(token.equals(up.path("uploadToken").asText()), 53003);
    Data.check("uploading".equals(up.path("status").asText()) && up.path("expireAt").asLong() > Data.now(), 53003);
    int total = up.path("totalParts").asInt();
    Data.check(n >= 1 && n <= total, 53004);
    long partSize = up.path("partSize").asLong(), size = up.path("size").asLong();
    long expected = Math.min(partSize, size - (n - 1) * partSize);
    byte[] bytes = request.getInputStream().readAllBytes();
    Data.check(bytes.length == expected, 53004);
    String dir = "parts/" + uploadId;
    Path dirPath = com.traveljournal.common.MediaFiles.resolve(dir);
    Files.createDirectories(dirPath);
    Files.write(dirPath.resolve(n + ".part"), bytes);
    String etag;
    try {
      etag = HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(bytes));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
    var etags = (com.fasterxml.jackson.databind.node.ObjectNode) up.path("partEtags");
    etags.put("" + n, etag);
    up.put("updatedAt", Data.now());
    mapper.upsert(owner, uploadId, up.path("tripId").asText(), up.toString());
    response.setStatus(200);
    response.setHeader("ETag", etag);
    response.setContentLength(0);
  }
}
