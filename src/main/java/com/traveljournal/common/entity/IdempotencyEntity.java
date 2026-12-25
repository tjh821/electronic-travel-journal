package com.traveljournal.common.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("tj_idempotency")
public class IdempotencyEntity {

  @TableId(type = IdType.INPUT)
  public String keyHash;

  public String fingerprint;
  public String response;
  public Long expires;
}
