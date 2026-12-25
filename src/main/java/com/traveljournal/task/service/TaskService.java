package com.traveljournal.task.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

public class TaskService extends Base {

  public TaskService(Data c) {
    super(c);
  }

  public Object getTask() {
    return c.get("task", p("id"));
  }

  public Object cancelTask() {
    var t = c.get("task", p("id"));
    check(
      Set.of("queued", "running").contains(t.path("status").asText()),
      60004
    );
    return c.put(
      "task",
      p("id"),
      t.path("tripId").asText(),
      t
        .put("status", "cancelled")
        .put("errorCode", 60003)
        .put("errorMessage", "任务已取消")
        .putNull("retryAfterSec")
        .putNull("result")
        .put("updatedAt", now())
    );
  }

  public Object recentTasks() {
    var all = rows("task");
    all.replaceAll(t -> select(t, "taskId taskType status updatedAt"));
    return page(all);
  }
}
