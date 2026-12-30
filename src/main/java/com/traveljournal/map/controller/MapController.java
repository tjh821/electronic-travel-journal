package com.traveljournal.map.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.map.service.MapService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class MapController {

  private final Api api;

  public MapController(Api api) {
    this.api = api;
  }

  /** 5.1 按关键词查景点位置 */
  @RequestMapping(path = "/map/pois", method = RequestMethod.GET)
  public Object searchPois(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("searchPois", request, path, body, c -> new MapService(c).searchPois());
  }

  /** 5.2 查找附近景点 */
  @RequestMapping(path = "/map/pois/nearby", method = RequestMethod.GET)
  public Object nearbyPois(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("nearbyPois", request, path, body, c -> new MapService(c).nearbyPois());
  }

  /** 5.3 计算两景点间的路线 */
  @RequestMapping(path = "/map/routes", method = RequestMethod.POST)
  public Object getRoute(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getRoute", request, path, body, c -> new MapService(c).getRoute());
  }
}
