package com.traveljournal.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.traveljournal.user.entity.SessionEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface SessionMapper extends BaseMapper<SessionEntity> {
  @Select(
    """
    SELECT account_id, identity_type FROM tj_session
    WHERE access_hash=#{hash} AND device=#{device} AND expires>#{now} FOR UPDATE
    """
  )
  SessionEntity lockAccess(
    @Param("hash") String hash,
    @Param("device") String device,
    @Param("now") long now
  );

  @Select(
    """
    SELECT access_hash, account_id FROM tj_session
    WHERE refresh_hash=#{hash} AND device=#{device} AND refresh_expires>#{now}
      AND identity_type='user' FOR UPDATE
    """
  )
  SessionEntity lockRefresh(
    @Param("hash") String hash,
    @Param("device") String device,
    @Param("now") long now
  );

  @Delete(
    """
    DELETE FROM tj_session WHERE expires<=#{now}
    AND (refresh_expires IS NULL OR refresh_expires<=#{now})
    """
  )
  int purgeExpired(@Param("now") long now);

  @Delete("DELETE FROM tj_session WHERE account_id=#{account}")
  int deleteByAccount(@Param("account") String account);
}
