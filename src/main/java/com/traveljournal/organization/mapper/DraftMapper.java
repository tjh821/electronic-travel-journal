package com.traveljournal.organization.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.organization.entity.DraftEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface DraftMapper extends DocumentMapper<DraftEntity> {
  @Override
  @Insert("INSERT INTO tj_draft " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
