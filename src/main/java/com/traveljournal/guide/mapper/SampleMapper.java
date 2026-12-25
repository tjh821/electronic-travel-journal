package com.traveljournal.guide.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.guide.entity.SampleEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface SampleMapper extends DocumentMapper<SampleEntity> {
  @Override
  @Insert("INSERT INTO tj_sample " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
