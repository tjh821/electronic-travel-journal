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

  @Select(
    """
    SELECT entity_id FROM tj_reaction WHERE owner_id=#{owner} AND deleted=0
      AND body->>'$.favorited'='true'
    """
  )
  java.util.List<String> favoritePostIds(@Param("owner") String owner);
}
