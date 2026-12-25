package com.traveljournal.upload.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.upload.entity.MaterialEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface MaterialMapper extends DocumentMapper<MaterialEntity> {
  @Override
  @Insert("INSERT INTO tj_material " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
