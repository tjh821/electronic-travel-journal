package com.traveljournal.trip.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.trip.entity.TripEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface TripMapper extends DocumentMapper<TripEntity> {
  @Override
  @Insert("INSERT INTO tj_trip " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
