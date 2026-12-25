package com.traveljournal.trip.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.trip.service.TripService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class TripController {

  private final Api api;

  public TripController(Api api) {
    this.api = api;
  }

  /** 4.1 创建旅行 */
  @RequestMapping(path = "/trips", method = RequestMethod.POST)
  public Object createTrip(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("createTrip", request, path, body, c ->
      new TripService(c).createTrip()
    );
  }

  /** 4.2 查询我的旅行 */
  @RequestMapping(path = "/trips", method = RequestMethod.GET)
  public Object listTrips(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("listTrips", request, path, body, c ->
      new TripService(c).listTrips()
    );
  }

  /** 4.3 修改未规划的旅行 */
  @RequestMapping(path = "/trips/{tripId}", method = RequestMethod.PUT)
  public Object editTrip(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("editTrip", request, path, body, c ->
      new TripService(c).editTrip()
    );
  }

  /** 6.2 读取旅行和完整行程 */
  @RequestMapping(path = "/trips/{tripId}", method = RequestMethod.GET)
  public Object getTrip(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getTrip", request, path, body, c ->
      new TripService(c).getTrip()
    );
  }

  /** 15.4 删除旅行数据 */
  @RequestMapping(path = "/trips/{tripId}", method = RequestMethod.DELETE)
  public Object eraseTrip(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("eraseTrip", request, path, body, c ->
      new TripService(c).eraseTrip()
    );
  }

  /** 15.1 加载首页 */
  @RequestMapping(path = "/home", method = RequestMethod.GET)
  public Object dashboard(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("dashboard", request, path, body, c ->
      new TripService(c).dashboard()
    );
  }

  /** 15.2 切换当前旅行 */
  @RequestMapping(path = "/me/current-trip", method = RequestMethod.PUT)
  public Object chooseTrip(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("chooseTrip", request, path, body, c ->
      new TripService(c).chooseTrip()
    );
  }

  /** 15.3 开始、结束或归档旅行 */
  @RequestMapping(path = "/trips/{tripId}/status", method = RequestMethod.PATCH)
  public Object changeTripState(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("changeTripState", request, path, body, c ->
      new TripService(c).changeTripState()
    );
  }
}
