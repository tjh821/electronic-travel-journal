package com.traveljournal.share.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.share.service.ShareService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class ShareController {

  private final Api api;

  public ShareController(Api api) {
    this.api = api;
  }

  /** 23.2 生成导出文件 */
  @RequestMapping(path = "/share-packages", method = RequestMethod.POST)
  public Object makeShare(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("makeShare", request, path, body, c ->
      new ShareService(c).makeShare()
    );
  }
}
