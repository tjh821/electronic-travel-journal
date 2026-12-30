package com.traveljournal.guide.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.guide.entity.PreviewEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface PreviewMapper extends DocumentMapper<PreviewEntity> {
  @Override
  @Insert("INSERT INTO tj_preview " + UPSERT)
  int upsert(@Param("owner") String owner, @Param("id") String id, @Param("trip") String trip, @Param("body") String body);
}
