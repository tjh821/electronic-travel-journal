package com.traveljournal.trip.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.trip.entity.PlanEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface PlanMapper extends DocumentMapper<PlanEntity> {
  @Override
  @Insert("INSERT INTO tj_plan " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
