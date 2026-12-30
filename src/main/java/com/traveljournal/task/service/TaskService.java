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
    var saved = c.put(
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
    if (Set.of("plan", "replan").contains(t.path("taskType").asText())) {
      var tripRow = c.find("trip", t.path("tripId").asText());
      if (tripRow != null && p("id").equals(tripRow.path("activeTaskId").asText())) {
        tripRow.putNull("activeTaskId");
        tripRow.put("updatedAt", now());
        c.put("trip", tripRow.path("tripId").asText(), tripRow.path("tripId").asText(), tripRow);
      }
    }
    return saved;
  }

  public Object recentTasks() {
    var all = rows("task");
    all.replaceAll(t -> select(t, "taskId taskType status updatedAt"));
    return page(all);
  }
}
