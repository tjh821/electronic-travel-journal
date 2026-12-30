package com.traveljournal.user.mapper;

import org.apache.ibatis.annotations.*;

/**
 * Physical deletes used only by account erasure. Every table passed here comes from
 * the fixed allow-list in AccountDeletionWorker, never from request input.
 */
@Mapper
public interface AccountPurgeMapper {
  @Delete("DELETE FROM ${table} WHERE owner_id=#{owner}")
  int purgeOwned(@Param("table") String table, @Param("owner") String owner);

  @Delete("DELETE FROM tj_account WHERE account_id=#{owner}")
  int purgeAccount(@Param("owner") String owner);
}
