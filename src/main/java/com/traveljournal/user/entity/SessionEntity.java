package com.traveljournal.user.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("tj_session")
public class SessionEntity {

  @TableId(type = IdType.INPUT)
  public String accessHash;

  public String refreshHash;
  public String accountId;
  public String device;
  public String identityType;
  public Long expires;
  public Long refreshExpires;
}
