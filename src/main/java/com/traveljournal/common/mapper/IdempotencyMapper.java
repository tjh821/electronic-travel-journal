package com.traveljournal.common.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.traveljournal.common.entity.IdempotencyEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface IdempotencyMapper extends BaseMapper<IdempotencyEntity> {
  @Delete(
    "DELETE FROM tj_idempotency WHERE key_hash=#{key} AND expires<=#{now}"
  )
  int deleteExpired(@Param("key") String key, @Param("now") long now);

  @Insert(
    """
    INSERT INTO tj_idempotency(key_hash,fingerprint,expires)
    VALUES(#{key},#{fingerprint},#{expires}) ON DUPLICATE KEY UPDATE key_hash=key_hash
    """
  )
  int reserve(
    @Param("key") String key,
    @Param("fingerprint") String fingerprint,
    @Param("expires") long expires
  );

  @Select(
    "SELECT fingerprint, response FROM tj_idempotency WHERE key_hash=#{key} FOR UPDATE"
  )
  IdempotencyEntity lock(@Param("key") String key);

  @Delete("DELETE FROM tj_idempotency WHERE expires<=#{now}")
  int purgeExpired(@Param("now") long now);
}
