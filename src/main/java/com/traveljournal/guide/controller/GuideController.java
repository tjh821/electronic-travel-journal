package com.traveljournal.guide.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.guide.service.GuideService;
import com.traveljournal.guide.service.NavService;
import com.traveljournal.guide.service.RouteMapService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class GuideController {

  private final Api api;

  public GuideController(Api api) {
    this.api = api;
  }

  /** 21.1 追加定位或手动打卡 */
  @RequestMapping(
    path = "/trips/{tripId}/track-samples",
    method = RequestMethod.POST
  )
  public Object addSamples(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("addSamples", request, path, body, c ->
      new GuideService(c).addSamples()
    );
  }

  /** 21.2 生成实际路线 */
  @RequestMapping(path = "/trips/{tripId}/tracks", method = RequestMethod.POST)
  public Object buildTrack(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("buildTrack", request, path, body, c ->
      new GuideService(c).buildTrack()
    );
  }

  /** 21.3 查看实际路线与统计 */
  @RequestMapping(
    path = "/trips/{tripId}/tracks/current",
    method = RequestMethod.GET
  )
  public Object getTrack(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getTrack", request, path, body, c ->
      new GuideService(c).getTrack()
    );
  }

  /** 21.4 手动调整实际路线 */
  @RequestMapping(
    path = "/trips/{tripId}/tracks/current",
    method = RequestMethod.PUT
  )
  public Object editTrack(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("editTrack", request, path, body, c ->
      new GuideService(c).editTrack()
    );
  }

  /** 20.1 试算导航路线 */
  @RequestMapping(
    path = "/trips/{tripId}/navigation/preview",
    method = RequestMethod.POST
  )
  public Object previewNav(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("previewNav", request, path, body, c ->
      new NavService(c).previewNav()
    );
  }

  /** 20.2 开始导航 */
  @RequestMapping(
    path = "/trips/{tripId}/navigation",
    method = RequestMethod.POST
  )
  public Object startNav(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("startNav", request, path, body, c ->
      new NavService(c).startNav()
    );
  }

  /** 20.3 读取导航状态 */
  @RequestMapping(path = "/navigation/{navId}", method = RequestMethod.GET)
  public Object readNav(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("readNav", request, path, body, c ->
      new NavService(c).readNav()
    );
  }

  /** 20.4 上报偏航 */
  @RequestMapping(
    path = "/navigation/{navId}/deviations",
    method = RequestMethod.POST
  )
  public Object offroute(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("offroute", request, path, body, c ->
      new NavService(c).offroute()
    );
  }

  /** 20.5 处理偏航、切换方式或结束 */
  @RequestMapping(
    path = "/navigation/{navId}/actions",
    method = RequestMethod.POST
  )
  public Object navDecision(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("navDecision", request, path, body, c ->
      new NavService(c).navDecision()
    );
  }

  /** 21.5 透明路线预览 */
  @RequestMapping(
    path = "/trips/{tripId}/route-previews",
    method = RequestMethod.POST
  )
  public Object routePreview(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("routePreview", request, path, body, c ->
      new RouteMapService(c).routePreview()
    );
  }

  /** 21.6 确认导入透明路线图 */
  @RequestMapping(
    path = "/trips/{tripId}/route-imports",
    method = RequestMethod.POST
  )
  public Object importMap(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("importMap", request, path, body, c ->
      new RouteMapService(c).importMap()
    );
  }
}
