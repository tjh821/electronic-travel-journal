package com.traveljournal.ledger.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.ledger.entity.ExpenseEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ExpenseMapper extends DocumentMapper<ExpenseEntity> {
  @Override
  @Insert("INSERT INTO tj_expense " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
