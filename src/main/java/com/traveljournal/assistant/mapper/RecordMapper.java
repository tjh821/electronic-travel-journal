package com.traveljournal.assistant.mapper;

import com.traveljournal.assistant.entity.RecordEntity;
import com.traveljournal.common.persistence.DocumentMapper;
import org.apache.ibatis.annotations.*;

@Mapper
public interface RecordMapper extends DocumentMapper<RecordEntity> {
  @Override
  @Insert("INSERT INTO tj_record " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
