package com.traveljournal.user.entity;

import com.baomidou.mybatisplus.annotation.*;

/** 验证码流水：只保存验证码摘要，不保存明文。 */
@TableName("tj_challenge")
public class ChallengeEntity {

  @TableId(type = IdType.INPUT)
  public String challengeId;

  public String phone;
  public String purpose;
  public String codeHash;
  public String device;
  public Long expires;
  public Long consumedAt;
  public Integer attempts;
  public Long createdAt;
}
