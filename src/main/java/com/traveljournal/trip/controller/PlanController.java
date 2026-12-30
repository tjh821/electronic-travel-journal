package com.traveljournal.trip.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.trip.service.PlanningService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class PlanController {

  private final Api api;

  public PlanController(Api api) {
    this.api = api;
  }

  /** 6.1 生成首版行程 */
  @RequestMapping(path = "/trips/{tripId}/plans/generate", method = RequestMethod.POST)
  public Object startPlan(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("startPlan", request, path, body, c -> new PlanningService(c).startPlan());
  }

  /** 6.3 修改行程并重算 */
  @RequestMapping(path = "/trips/{tripId}/plans/replan", method = RequestMethod.POST)
  public Object replan(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("replan", request, path, body, c -> new PlanningService(c).replan());
  }

  /** 15.5 按描述推荐目的地 */
  @RequestMapping(path = "/destinations/recommendations", method = RequestMethod.POST)
  public Object recommend(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("recommend", request, path, body, c -> new PlanningService(c).recommend());
  }
}
