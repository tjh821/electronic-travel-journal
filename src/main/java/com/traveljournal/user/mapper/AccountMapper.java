package com.traveljournal.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.traveljournal.user.entity.AccountEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface AccountMapper extends BaseMapper<AccountEntity> {
  @Insert(
    """
    INSERT IGNORE INTO tj_account(account_id, phone, created_at)
    VALUES(#{accountId}, #{phone}, #{createdAt})
    """
  )
  int insertIgnore(AccountEntity account);

  @Select(
    """
    SELECT account_id, phone, created_at FROM tj_account
    WHERE phone=#{phone} FOR UPDATE
    """
  )
  AccountEntity lockByPhone(@Param("phone") String phone);

  @Select(
    """
    SELECT account_id, phone, created_at FROM tj_account
    WHERE account_id=#{accountId}
    """
  )
  AccountEntity findById(@Param("accountId") String accountId);
}
