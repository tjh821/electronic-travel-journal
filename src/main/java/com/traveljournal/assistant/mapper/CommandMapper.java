package com.traveljournal.assistant.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.assistant.entity.CommandEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface CommandMapper extends DocumentMapper<CommandEntity> {
  @Override
  @Insert("INSERT INTO tj_command " + UPSERT)
  int upsert(@Param("owner") String owner, @Param("id") String id, @Param("trip") String trip, @Param("body") String body);
}
