package com.traveljournal.community.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.community.entity.ReportEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ReportMapper extends DocumentMapper<ReportEntity> {
  @Override
  @Insert("INSERT INTO tj_report " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
