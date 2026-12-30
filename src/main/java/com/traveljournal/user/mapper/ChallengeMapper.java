package com.traveljournal.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.traveljournal.user.entity.ChallengeEntity;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ChallengeMapper extends BaseMapper<ChallengeEntity> {
  @Select(
    """
    SELECT created_at FROM tj_challenge
    WHERE phone=#{phone} AND purpose=#{purpose}
    ORDER BY created_at DESC LIMIT 1
    """
  )
  Long lastCreatedAtByPhone(
    @Param("phone") String phone,
    @Param("purpose") String purpose
  );

  @Select(
    """
    SELECT created_at FROM tj_challenge
    WHERE device=#{device} AND purpose=#{purpose}
    ORDER BY created_at DESC LIMIT 1
    """
  )
  Long lastCreatedAtByDevice(
    @Param("device") String device,
    @Param("purpose") String purpose
  );

  /** 一次性消费：只有未过期、未消费、未超限的流水能更新成功。 */
  @Update(
    """
    UPDATE tj_challenge SET consumed_at=#{now}
    WHERE challenge_id=#{id} AND purpose='login'
      AND consumed_at IS NULL AND expires>#{now} AND attempts<#{maxAttempts}
    """
  )
  int consume(
    @Param("id") String id,
    @Param("now") long now,
    @Param("maxAttempts") int maxAttempts
  );

  /** Same one-time rule for a specific sensitive-operation purpose. */
  @Update(
    """
    UPDATE tj_challenge SET consumed_at=#{now}
    WHERE challenge_id=#{id} AND purpose=#{purpose}
      AND consumed_at IS NULL AND expires>#{now} AND attempts<#{maxAttempts}
    """
  )
  int consumeForPurpose(
    @Param("id") String id,
    @Param("purpose") String purpose,
    @Param("now") long now,
    @Param("maxAttempts") int maxAttempts
  );

  @Delete("DELETE FROM tj_challenge WHERE phone=#{phone}")
  int deleteByPhone(@Param("phone") String phone);

  @Update(
    """
    UPDATE tj_challenge SET attempts=attempts+1
    WHERE challenge_id=#{id} AND consumed_at IS NULL
      AND expires>#{now} AND attempts<#{maxAttempts}
    """
  )
  int incrementAttempts(
    @Param("id") String id,
    @Param("now") long now,
    @Param("maxAttempts") int maxAttempts
  );
}
