package com.traveljournal.common;

import static com.traveljournal.common.Data.now;

import com.traveljournal.common.mapper.IdempotencyMapper;
import com.traveljournal.common.persistence.JournalStore;
import com.traveljournal.guide.service.GuideService;
import com.traveljournal.task.mapper.TaskMapper;
import com.traveljournal.user.mapper.SessionMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

@Component
public class TrackWorker {

  private final JournalStore db;
  private final SessionMapper sessions;
  private final IdempotencyMapper requests;
  private final TaskMapper tasks;

  public TrackWorker(
    JournalStore db,
    SessionMapper sessions,
    IdempotencyMapper requests,
    TaskMapper tasks
  ) {
    this.db = db;
    this.sessions = sessions;
    this.requests = requests;
    this.tasks = tasks;
  }

  @Scheduled(fixedDelay = 3600000)
  public void purgeExpired() {
    requests.purgeExpired(now());
    sessions.purgeExpired(now());
  }

  @Scheduled(fixedDelay = 1000)
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public void run() {
    var row = tasks.nextTrack(now() - 2);
    if (row == null) return;
    var c = new Data(db);
    c.user = row.ownerId;
    c.params.put("tripId", row.tripId);
    db.lockAccount(c.user);
    if (c.find("task", row.entityId) != null) {
      new GuideService(c).process(row.entityId);
    }
  }
}
