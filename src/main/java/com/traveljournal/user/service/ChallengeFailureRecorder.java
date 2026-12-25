package com.traveljournal.user.service;

import com.traveljournal.user.mapper.ChallengeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 错误次数需独立提交，不能随外层登录事务一起回滚。 */
@Service
public class ChallengeFailureRecorder {

  private final ChallengeMapper challenges;

  public ChallengeFailureRecorder(ChallengeMapper challenges) {
    this.challenges = challenges;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void record(String challengeId, long now) {
    challenges.incrementAttempts(
      challengeId,
      now,
      LoginService.MAX_ATTEMPTS
    );
  }
}
