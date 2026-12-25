package com.traveljournal.notebook.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.notebook.entity.JournalEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface JournalMapper extends DocumentMapper<JournalEntity> {
  @Override
  @Insert("INSERT INTO tj_journal " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
