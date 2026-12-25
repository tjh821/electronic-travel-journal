package com.traveljournal.user.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.user.entity.ProfileEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ProfileMapper extends DocumentMapper<ProfileEntity> {
  @Override
  @Insert("INSERT INTO tj_profile " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );

  @Select("SELECT seq FROM tj_profile WHERE owner_id=#{owner} FOR UPDATE")
  Long lockAccount(@Param("owner") String owner);
}
