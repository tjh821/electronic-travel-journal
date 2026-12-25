package com.traveljournal.assistant.mapper;

import com.traveljournal.assistant.entity.MessageEntity;
import com.traveljournal.common.persistence.DocumentMapper;
import org.apache.ibatis.annotations.*;

@Mapper
public interface MessageMapper extends DocumentMapper<MessageEntity> {
  @Override
  @Insert("INSERT INTO tj_message " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
