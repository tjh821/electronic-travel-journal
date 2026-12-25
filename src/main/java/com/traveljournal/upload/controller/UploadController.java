package com.traveljournal.upload.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.upload.service.UploadService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class UploadController {

  private final Api api;

  public UploadController(Api api) {
    this.api = api;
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
}
