package com.traveljournal.user.entity;

import com.baomidou.mybatisplus.annotation.*;

/** 正式账号：手机号规范化后唯一。 */
@TableName("tj_account")
public class AccountEntity {

  @TableId(type = IdType.INPUT)
  public String accountId;

  public String phone;
  public Long createdAt;
}
