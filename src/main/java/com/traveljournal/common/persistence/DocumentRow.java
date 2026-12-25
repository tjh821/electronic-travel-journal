package com.traveljournal.common.persistence;

import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;

/** 业务表共用的物理列。version 由 MySQL 从 body 生成，只读。 */
public abstract class DocumentRow {

  @TableId(type = IdType.AUTO)
  public Long seq;

  public String ownerId;
  public String entityId;
  public String tripId;
  public String body;

  @TableField(
    insertStrategy = FieldStrategy.NEVER,
    updateStrategy = FieldStrategy.NEVER
  )
  public Integer version;

  @TableLogic
  public Integer deleted;

  public LocalDateTime updatedAt;
}
