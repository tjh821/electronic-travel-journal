package com.traveljournal.organization.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.organization.service.OrganizationService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class OrganizationController {

  private final Api api;

  public OrganizationController(Api api) {
    this.api = api;
  }

  /** 17.2 查询分类详情 */
  @RequestMapping(
    path = "/organizations/{batchId}/items",
    method = RequestMethod.GET
  )
  public Object findings(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("findings", request, path, body, c ->
      new OrganizationService(c).findings()
    );
  }

  /** 17.3 手动修改分类与关联 */
  @RequestMapping(
    path = "/organization-items/{itemId}",
    method = RequestMethod.PATCH
  )
  public Object correctItem(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("correctItem", request, path, body, c ->
      new OrganizationService(c).correctItem()
    );
  }

  /** 17.4 刷新批次摘要 */
  @RequestMapping(path = "/organizations/{batchId}", method = RequestMethod.GET)
  public Object getBatch(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getBatch", request, path, body, c ->
      new OrganizationService(c).getBatch()
    );
  }

  /** 18.1 预览生成范围和内容块 */
  @RequestMapping(
    path = "/trips/{tripId}/journal-previews",
    method = RequestMethod.POST
  )
  public Object previewDraft(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("previewDraft", request, path, body, c ->
      new OrganizationService(c).previewDraft()
    );
  }

  /** 23.1 预览导出并复制摘要 */
  @RequestMapping(path = "/share-previews", method = RequestMethod.POST)
  public Object sharePreview(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("sharePreview", request, path, body, c ->
      new OrganizationService(c).sharePreview()
    );
  }

  /** 17.1 按明确指令整理 */
  @RequestMapping(path = "/trips/{tripId}/organizations", method = RequestMethod.POST)
  public Object organize(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("organize", request, path, body, c ->
      new OrganizationService(c).organize()
    );
  }

  /** 18.2 以指令生成可编辑手帐 */
  @RequestMapping(path = "/trips/{tripId}/journal-generations", method = RequestMethod.POST)
  public Object generateDraft(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("generateDraft", request, path, body, c ->
      new OrganizationService(c).generateDraft()
    );
  }
}
