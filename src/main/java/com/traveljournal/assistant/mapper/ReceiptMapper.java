package com.traveljournal.assistant.mapper;

import com.traveljournal.assistant.entity.ReceiptEntity;
import com.traveljournal.common.persistence.DocumentMapper;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ReceiptMapper extends DocumentMapper<ReceiptEntity> {
  @Override
  @Insert("INSERT INTO tj_receipt " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
