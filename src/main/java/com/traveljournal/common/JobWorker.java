package com.traveljournal.common;

import static com.traveljournal.common.Data.now;

import com.traveljournal.common.persistence.JournalStore;
import com.traveljournal.task.mapper.TaskMapper;
import com.traveljournal.trip.service.PlanningService;
import com.traveljournal.upload.service.UploadService;
import java.util.Set;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Picks up durable queued jobs (planning, generation, organization, packaging).
 *
 * <p>No transaction is opened here: each job type decides its own short DB transactions via
 * {@link AccountTx}, and all slow external calls (AI, AMap, OSS) happen outside any account lock.</p>
 */
@Component
public class JobWorker {

  private final JournalStore db;
  private final TaskMapper tasks;

  public JobWorker(JournalStore db, TaskMapper tasks) {
    this.db = db;
    this.tasks = tasks;
  }

  @Scheduled(fixedDelay = 800)
  public void run() {
    var row = tasks.nextJob(now() - 1);
    if (row == null) return;
    var c = new Data(db);
    c.user = row.ownerId;
    c.params.put("tripId", row.tripId);
    var task = c.find("task", row.entityId);
    if (task == null) return;
    String type = task.path("taskType").asText();
    if (Set.of("plan", "replan").contains(type)) {
      new PlanningService(c).process(row.entityId);
      return;
    }
    if ("image".equals(type)) {
      // 生图：外部调用在锁外，只在落库两个短事务里加账号锁
      new UploadService(c).processImage(row.entityId);
      return;
    }
    if ("package".equals(type) || "account_export".equals(type)) {
      // 打包/导出：文件渲染与 OSS 上传在锁外，服务自己在收尾短事务里加账号锁
      JobHandlers.dispatch(type, c, row.entityId);
      return;
    }
    // 纯本地 DB 任务：整个任务很短且不访问网络，在一个账号事务内完成
    AccountTx.run(row.ownerId, () -> JobHandlers.dispatch(type, c, row.entityId));
  }
}
