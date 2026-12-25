package com.traveljournal.common.persistence;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Param;

/** 每张表由具体 Mapper 固定表名，外部参数仅作为绑定值。 */
public interface DocumentMapper<T extends DocumentRow> extends BaseMapper<T> {
  String UPSERT = """
  (owner_id,entity_id,trip_id,body) VALUES (#{owner},#{id},#{trip},#{body})
  ON DUPLICATE KEY UPDATE body=#{body},trip_id=#{trip}
  """;

  int upsert(
    @Param("owner") String owner,
    @Param("id") String id,
    @Param("trip") String trip,
    @Param("body") String body
  );

  default T findOwned(String owner, String id) {
    return selectOne(
      new QueryWrapper<T>()
        .select("body")
        .eq("owner_id", owner)
        .eq("entity_id", id)
    );
  }

  default List<T> listOwned(String owner, String trip, boolean bySequence) {
    return selectList(
      new QueryWrapper<T>()
        .select("body")
        .eq("owner_id", owner)
        .eq(trip != null, "trip_id", trip)
        .orderByDesc(!bySequence, "updated_at")
        .orderByDesc("seq")
    );
  }

  default void removeOwned(String owner, String id) {
    delete(new QueryWrapper<T>().eq("owner_id", owner).eq("entity_id", id));
  }

  default void removeTrip(String owner, String trip) {
    delete(new QueryWrapper<T>().eq("owner_id", owner).eq("trip_id", trip));
  }
}
