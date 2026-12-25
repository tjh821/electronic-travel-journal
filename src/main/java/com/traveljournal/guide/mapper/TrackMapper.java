package com.traveljournal.guide.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.guide.entity.TrackEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface TrackMapper extends DocumentMapper<TrackEntity> {
  @Override
  @Insert("INSERT INTO tj_track " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
