package com.traveljournal.user.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.user.entity.ConsentEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ConsentMapper extends DocumentMapper<ConsentEntity> {
  @Override
  @Insert("INSERT INTO tj_consent " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
