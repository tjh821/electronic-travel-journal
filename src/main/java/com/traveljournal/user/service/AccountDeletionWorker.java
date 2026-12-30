package com.traveljournal.user.service;

import com.traveljournal.common.Data;
import com.traveljournal.common.MediaFiles;
import com.traveljournal.common.persistence.JournalStore;
import com.traveljournal.user.mapper.AccountDeletionMapper;
import com.traveljournal.user.mapper.AccountPurgeMapper;
import com.traveljournal.user.mapper.SessionMapper;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

/**
 * Deferred physical erase after 14.10 accepts an account deletion. Runs in one transaction:
 * remove private/public files first, then hard-delete every owner-scoped row and the queue job.
 */
@Component
public class AccountDeletionWorker {

  private static final Logger log = LoggerFactory.getLogger(AccountDeletionWorker.class);
  private static final List<String> OWNED_TABLES = List.of(
    "tj_profile", "tj_consent", "tj_trip", "tj_budget", "tj_expense", "tj_message",
    "tj_record", "tj_receipt", "tj_journal", "tj_task", "tj_material", "tj_batch",
    "tj_finding", "tj_draft", "tj_sample", "tj_track", "tj_publication", "tj_post",
    "tj_reaction", "tj_report", "tj_plan", "tj_poi", "tj_command", "tj_upload",
    "tj_nav", "tj_preview"
  );

  private final JournalStore db;
  private final AccountDeletionMapper jobs;
  private final AccountPurgeMapper purge;
  private final SessionMapper sessions;

  public AccountDeletionWorker(
    JournalStore db,
    AccountDeletionMapper jobs,
    AccountPurgeMapper purge,
    SessionMapper sessions
  ) {
    this.db = db;
    this.jobs = jobs;
    this.purge = purge;
    this.sessions = sessions;
  }

  @Scheduled(fixedDelay = 500)
  @Transactional(isolation = Isolation.READ_COMMITTED)
  public void run() {
    var row = jobs.nextQueued();
    if (row == null) return;
    var c = new Data(db);
    c.user = row.ownerId;
    var job = c.find("accountDeletion", row.entityId);
    if (job == null) return;
    String owner = row.ownerId;

    // 1. Privacy files: uploaded/material originals, route previews, exports, public snapshots,
    //    and local multipart staging chunks.
    for (var m : c.list("material", null)) {
      String rel = m.path("filePath").asText("");
      if (!rel.isEmpty()) safeDelete(rel);
    }
    for (var p : c.list("preview", null)) {
      String rel = p.path("filePath").asText("");
      if (!rel.isEmpty()) safeDelete(rel);
    }
    for (var t : c.list("task", null)) {
      for (var f : t.path("packageFiles")) {
        String rel = f.path("path").asText("");
        if (!rel.isEmpty()) safeDelete(rel);
      }
    }
    for (var post : c.list("post", null)) {
      String postId = post.path("postId").asText("");
      var publicFiles = post.path("publicFiles");
      if (postId.isEmpty() || !publicFiles.isObject()) continue;
      var it = publicFiles.fieldNames();
      while (it.hasNext()) {
        String name = it.next();
        if (name.matches("[A-Za-z0-9._-]+")) safeDelete("public/" + postId + "/" + name);
      }
    }
    for (var up : c.list("upload", null)) {
      String uploadId = up.path("uploadId").asText("");
      if (uploadId.isEmpty()) continue;
      int total = up.path("totalParts").asInt(0);
      for (int n = 1; n <= total; n++) safeDelete("parts/" + uploadId + "/" + n + ".part");
    }

    // 2. Hard-delete all owner rows (not the generic soft @TableLogic delete).
    for (String table : OWNED_TABLES) purge.purgeOwned(table, owner);
    sessions.deleteByAccount(owner);
    purge.purgeAccount(owner);
    // 3. Finally remove queue entries (including the currently claimed job).
    purge.purgeOwned("tj_account_deletion", owner);
  }

  private static void safeDelete(String relative) {
    try {
      MediaFiles.delete(relative);
    } catch (RuntimeException e) {
      // DB erasure must still finish even if object storage cleanup fails for one object.
      log.warn("account deletion file cleanup failed for one object");
    }
  }
}
