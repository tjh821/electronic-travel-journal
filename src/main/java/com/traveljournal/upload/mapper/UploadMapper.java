package com.traveljournal.upload.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.upload.entity.UploadEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface UploadMapper extends DocumentMapper<UploadEntity> {
  @Override
  @Insert("INSERT INTO tj_upload " + UPSERT)
  int upsert(@Param("owner") String owner, @Param("id") String id, @Param("trip") String trip, @Param("body") String body);
}
