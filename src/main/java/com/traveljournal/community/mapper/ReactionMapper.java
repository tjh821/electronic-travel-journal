package com.traveljournal.community.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.community.entity.ReactionEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ReactionMapper extends DocumentMapper<ReactionEntity> {
  @Override
  @Insert("INSERT INTO tj_reaction " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
