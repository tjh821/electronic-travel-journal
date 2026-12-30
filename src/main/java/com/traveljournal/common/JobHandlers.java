package com.traveljournal.common;

import com.traveljournal.organization.service.OrganizationService;
import com.traveljournal.share.service.ShareService;
import com.traveljournal.upload.service.UploadService;
import com.traveljournal.user.service.AccountService;

/** Extension point for non-plan background job types. */
public final class JobHandlers {
  private JobHandlers() {}

  public static void dispatch(String type, Data c, String taskId) {
    switch (type) {
      case "image" -> new UploadService(c).processImage(taskId);
      case "organize" -> new OrganizationService(c).processOrganize(taskId);
      case "journal" -> new OrganizationService(c).processJournal(taskId);
      case "package" -> new ShareService(c).processPackage(taskId);
      case "account_export" -> new AccountService(c).processExport(taskId);
      default -> {
        // unknown job types are ignored (their task stays queued)
      }
    }
  }
}
