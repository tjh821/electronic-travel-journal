package com.traveljournal.guide.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.guide.service.GuideService;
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
}
