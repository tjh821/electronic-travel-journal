package com.traveljournal.trip.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.trip.entity.PoiEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface PoiMapper extends DocumentMapper<PoiEntity> {
  @Override
  @Insert("INSERT INTO tj_poi " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
