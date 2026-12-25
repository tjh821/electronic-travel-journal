package com.traveljournal.organization.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.organization.entity.FindingEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface FindingMapper extends DocumentMapper<FindingEntity> {
  @Override
  @Insert("INSERT INTO tj_finding " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
