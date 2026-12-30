package com.traveljournal.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.traveljournal.common.persistence.DocumentRow;

/** Durable queue entry for background erasure of one account's owner-scoped data. */
@TableName("tj_account_deletion")
public class AccountDeletionEntity extends DocumentRow {}
