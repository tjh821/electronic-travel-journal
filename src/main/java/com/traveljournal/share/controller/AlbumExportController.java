package com.traveljournal.share.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.share.service.AlbumExportService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class AlbumExportController {

  private final Api api;

  public AlbumExportController(Api api) {
    this.api = api;
  }

  /** 13.1 创建相册导出任务 */
  @RequestMapping(path = "/album-exports", method = RequestMethod.POST)
  public Object start(
    HttpServletRequest request,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("startAlbumExport", request, Map.of(), body, c ->
      new AlbumExportService(c).start()
    );
  }

  /** 13.2 查询相册导出任务 */
  @RequestMapping(path = "/album-exports/{id}", method = RequestMethod.GET)
  public Object get(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getAlbumExport", request, path, body, c ->
      new AlbumExportService(c).get()
    );
  }

  /** 13.3 取消相册导出任务 */
  @RequestMapping(path = "/album-exports/{id}/cancel", method = RequestMethod.POST)
  public Object cancel(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("cancelAlbumExport", request, path, body, c ->
      new AlbumExportService(c).cancel()
    );
  }
}
