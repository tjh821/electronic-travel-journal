package com.traveljournal.task.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.traveljournal.common.Api;
import com.traveljournal.task.service.TaskService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
public class TaskController {

  private final Api api;

  public TaskController(Api api) {
    this.api = api;
  }

  /** 7.1 查询任务状态与结果 */
  @RequestMapping(path = "/tasks/{id}", method = RequestMethod.GET)
  public Object getTask(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("getTask", request, path, body, c ->
      new TaskService(c).getTask()
    );
  }

  /** 7.2 取消未完成任务 */
  @RequestMapping(path = "/tasks/{id}/cancel", method = RequestMethod.POST)
  public Object cancelTask(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("cancelTask", request, path, body, c ->
      new TaskService(c).cancelTask()
    );
  }

  /** 7.3 找回进行中或历史任务 */
  @RequestMapping(path = "/trips/{tripId}/tasks", method = RequestMethod.GET)
  public Object recentTasks(
    HttpServletRequest request,
    @PathVariable Map<String, String> path,
    @RequestBody(required = false) JsonNode body
  ) {
    return api.execute("recentTasks", request, path, body, c ->
      new TaskService(c).recentTasks()
    );
  }
}
