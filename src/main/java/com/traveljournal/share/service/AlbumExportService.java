package com.traveljournal.share.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.node.*;
import com.traveljournal.common.*;
import java.util.*;

/**
 * 13.1-13.3 album export endpoints. Album jobs reuse the package task queue, PNG renderer and
 * private export download route; this adapter owns the album-specific request, status and cancel
 * semantics.
 */
public class AlbumExportService extends Base {

  public AlbumExportService(Data c) {
    super(c);
  }

  public Object start() {
    String journalId = s("journalId");
    var journal = c.get("journal", journalId);
    check(journal.path("version").asInt() == b.path("version").asInt(), 70002);
    check(
      journal.path("blocks").isArray() && !journal.path("blocks").isEmpty(),
      70003
    );
    String tripId = journal.path("tripId").asText();
    var input = obj(
      "journalId",
      journalId,
      "version",
      b.path("version").asInt(),
      "format",
      "album_png",
      "includeArchive",
      false,
      "album",
      true
    );
    // Album exports are snapshots: editing the journal while the task is pending must not change
    // the rendered pages or fail the job with a stale version.
    input.set("journalSnapshot", journal.deepCopy());
    var task = enqueue("package", tripId, input);
    return obj(
      "exportId",
      task.path("taskId").asText(),
      "status",
      "queued"
    );
  }

  public Object get() {
    return view(albumTask(p("id")));
  }

  public Object cancel() {
    var task = albumTask(p("id"));
    String status = task.path("status").asText();
    if ("cancelled".equals(status)) return view(task);
    check(
      !Set.of("succeeded", "failed", "timeout", "cancelled").contains(status),
      70010
    );
    task
      .put("status", "cancelled")
      .put("errorCode", 70011)
      .put("errorMessage", "任务已取消")
      .putNull("retryAfterSec")
      .putNull("result")
      .put("updatedAt", now());
    c.put("task", task.path("taskId").asText(), task.path("tripId").asText(), task);
    return view(task);
  }

  private ObjectNode albumTask(String exportId) {
    var task = c.find("task", exportId);
    check(
      task != null &&
        "package".equals(task.path("taskType").asText()) &&
        task.path("input").path("album").asBoolean(false),
      70008
    );
    return task;
  }

  private ObjectNode view(ObjectNode task) {
    String exportId = task.path("taskId").asText();
    String status = task.path("status").asText();
    var input = task.path("input");
    ArrayNode files = JSON.createArrayNode();
    if ("succeeded".equals(status)) {
      var stored = task.path("packageFiles");
      check(stored.isArray() && !stored.isEmpty(), 70009);
      for (var file : stored) {
        String rel = file.path("path").asText("");
        check(!rel.isEmpty() && MediaFiles.exists(rel), 70009);
      }
      long exp = task.path("packageExpireAt").asLong(0);
      String token = task.path("packageToken").asText("");
      boolean reissued = exp <= now() || token.isEmpty();
      if (reissued) {
        token = id() + id();
        exp = now() + 3600;
        task
          .put("packageToken", token)
          .put("packageExpireAt", exp)
          .put("updatedAt", now());
        var resultFiles = new ArrayNode(JSON.getNodeFactory());
        for (int i = 0; i < stored.size(); i++) {
          var file = stored.get(i);
          resultFiles.add(
            obj(
              "name",
              file.path("name").asText(),
              "mimeType",
              file.path("mimeType").asText("image/png"),
              "size",
              file.path("size").asLong(),
              "url",
              exportUrl(exportId, i, token, exp),
              "expireAt",
              exp
            )
          );
        }
        var result = task.path("result");
        if (result.path("packageResult").isObject()) {
          ((ObjectNode) result.path("packageResult")).set("files", resultFiles);
          task.set("result", result);
        }
        c.put("task", exportId, task.path("tripId").asText(), task);
      }
      for (int i = 0; i < stored.size(); i++) {
        var file = stored.get(i);
        files.add(
          obj(
            "index",
            i + 1,
            "fileName",
            file.path("name").asText(),
            "downloadUrl",
            exportUrl(exportId, i, token, exp),
            "expireAt",
            exp,
            "fileSize",
            file.path("size").asLong()
          )
        );
      }
    }
    return obj(
      "exportId",
      exportId,
      "journalId",
      input.path("journalId").asText(),
      "version",
      input.path("version").asInt(),
      "mimeType",
      "image/png",
      "status",
      status,
      "progress",
      task.path("progress").asInt(),
      "errorCode",
      task.hasNonNull("errorCode") ? task.get("errorCode").asInt() : null,
      "errorMessage",
      task.hasNonNull("errorMessage") ? task.get("errorMessage").asText() : null,
      "retryAfterSec",
      task.hasNonNull("retryAfterSec") ? task.get("retryAfterSec").asInt() : null,
      "files",
      files
    );
  }

  private String exportUrl(String taskId, int index, String token, long expires) {
    return (
      MediaFiles.base() +
      "/media/exports/" +
      taskId +
      "/" +
      index +
      "?owner=" +
      c.user +
      "&token=" +
      token +
      "&expires=" +
      expires
    );
  }
}
