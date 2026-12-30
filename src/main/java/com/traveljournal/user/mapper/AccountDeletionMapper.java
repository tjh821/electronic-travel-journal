package com.traveljournal.user.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.user.entity.AccountDeletionEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface AccountDeletionMapper extends DocumentMapper<AccountDeletionEntity> {
  @Override
  @Insert("INSERT INTO tj_account_deletion " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );

  /**
   * Claim one queued erasure job. The surrounding worker transaction owns the lock;
   * SKIP LOCKED keeps concurrent workers from blocking on the same account.
   */
  @Select(
    """
    SELECT owner_id, entity_id FROM tj_account_deletion
    WHERE deleted=0 AND body->>'$.status'='queued'
    ORDER BY seq LIMIT 1 FOR UPDATE SKIP LOCKED
    """
  )
  AccountDeletionEntity nextQueued();
}
