package com.traveljournal.guide.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.guide.entity.NavEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface NavMapper extends DocumentMapper<NavEntity> {
  @Override
  @Insert("INSERT INTO tj_nav " + UPSERT)
  int upsert(@Param("owner") String owner, @Param("id") String id, @Param("trip") String trip, @Param("body") String body);
}
