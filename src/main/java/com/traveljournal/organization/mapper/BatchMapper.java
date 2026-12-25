package com.traveljournal.organization.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.organization.entity.BatchEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface BatchMapper extends DocumentMapper<BatchEntity> {
  @Override
  @Insert("INSERT INTO tj_batch " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
