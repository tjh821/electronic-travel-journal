package com.traveljournal.ledger.mapper;

import com.traveljournal.common.persistence.DocumentMapper;
import com.traveljournal.ledger.entity.BudgetEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface BudgetMapper extends DocumentMapper<BudgetEntity> {
  @Override
  @Insert("INSERT INTO tj_budget " + UPSERT)
  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );
}
