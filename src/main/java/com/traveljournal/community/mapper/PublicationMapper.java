package com.traveljournal.community.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.community.entity.PublicationEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface PublicationMapper extends DocumentMapper<PublicationEntity> {
  @Override
  @Insert("INSERT INTO tj_publication " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
