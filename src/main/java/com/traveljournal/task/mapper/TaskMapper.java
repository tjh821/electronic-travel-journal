package com.traveljournal.task.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.task.entity.TaskEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface TaskMapper extends DocumentMapper<TaskEntity> {
  @Override
  @Insert("INSERT INTO tj_task " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );

  @Select(
    """
    SELECT owner_id, entity_id, trip_id FROM tj_task
    WHERE deleted=0 AND body->>'$.status'='queued'
      AND body->>'$.taskType'='track' AND body->>'$.createdAt' <= #{cutoff}
    ORDER BY seq LIMIT 1
    """
  )
  TaskEntity nextTrack(@Param("cutoff") long cutoff);

  @Select(
    """
    SELECT owner_id, entity_id, trip_id FROM tj_task
    WHERE deleted=0 AND body->>'$.status'='queued'
      AND body->>'$.taskType' IN ('plan','replan','image','organize','journal','package','account_export')
      AND body->>'$.createdAt' <= #{cutoff}
    ORDER BY seq LIMIT 1
    """
  )
  TaskEntity nextJob(@Param("cutoff") long cutoff);
}
