package com.traveljournal.community.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.community.entity.PostEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface PostMapper extends DocumentMapper<PostEntity> {
  @Override
  @Insert("INSERT INTO tj_post " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );

  @Select(
    """
    SELECT body FROM tj_post WHERE entity_id=#{id}
      AND deleted=0 AND body->>'$.visibility'='public' FOR UPDATE
    """
  )
  java.util.List<String> lockPublic(@Param("id") String id);

  @Update(
    """
    UPDATE tj_post SET body=#{body} WHERE entity_id=#{id}
      AND deleted=0 AND body->>'$.visibility'='public'
    """
  )
  int updatePublic(@Param("id") String id, @Param("body") String body);

  @Select(
    """
    SELECT body FROM tj_post WHERE deleted=0
      AND body->>'$.visibility'='public' AND body->>'$.status'='published'
    """
  )
  java.util.List<String> listPublicPosts();

  @Select(
    """
    SELECT body FROM tj_post WHERE entity_id=#{id} AND deleted=0
      AND body->>'$.visibility'='public' AND body->>'$.status'='published'
    LIMIT 1
    """
  )
  String findPublicBody(@Param("id") String id);

  /** Immediately withdraw every public snapshot owned by an account. */
  @Update(
    """
    UPDATE tj_post SET body=JSON_SET(body,
      '$.visibility','private','$.status','private','$.updatedAt',#{now})
    WHERE owner_id=#{owner} AND deleted=0
    """
  )
  int revokePublicByOwner(@Param("owner") String owner, @Param("now") long now);
}
