package com.traveljournal.user.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.traveljournal.common.security.AccessTokens;
import com.traveljournal.user.entity.SessionEntity;
import com.traveljournal.user.mapper.SessionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {

  /** 普通访问令牌有效期：15000 分钟（900000 秒）。 */
  private static final long ACCESS_TTL_SECONDS = 15_000L * 60;

  private final SessionMapper sessions;
  private final AccessTokens tokens;

  public SessionService(SessionMapper sessions, AccessTokens tokens) {
    this.sessions = sessions;
    this.tokens = tokens;
  }

  /** JWT 验签通过后还需检查当前设备会话，支持退出和轮换立即生效。 */
  public AccessTokens.Identity authenticate(String raw, String device) {
    var identity = tokens.verify(raw, device);
    var session = sessions.lockAccess(hash(raw), device, now());
    check(
      session != null &&
        identity.account().equals(session.accountId) &&
        identity.role().equals(session.identityType),
      10401
    );
    return identity;
  }

  public ObjectNode issue(String account, String device, boolean guest) {
    return issue(account, device, guest, guest);
  }

  public ObjectNode issue(
    String account,
    String device,
    boolean guest,
    boolean isNew
  ) {
    var session = new SessionEntity();
    session.accountId = account;
    session.device = device;
    session.identityType = guest ? "guest" : "user";
    session.expires = now() + ACCESS_TTL_SECONDS;
    session.refreshExpires = guest ? null : now() + 2592000;
    String access = tokens.issue(
      account,
      session.identityType,
      device,
      session.expires
    );
    String refresh = guest ? null : id() + id();
    session.accessHash = hash(access);
    session.refreshHash = guest ? null : hash(refresh);
    sessions.insert(session);
    return obj(
      "accountId",
      account,
      "role",
      session.identityType,
      "accessToken",
      access,
      "expireAt",
      session.expires,
      "refreshToken",
      refresh,
      "refreshExpireAt",
      session.refreshExpires,
      "isNew",
      isNew
    );
  }

  @Transactional
  public ObjectNode rotate(String refresh, String device) {
    var previous = sessions.lockRefresh(hash(refresh), device, now());
    check(previous != null, 40003);
    sessions.deleteById(previous.accessHash);
    return issue(previous.accountId, device, false);
  }

  public void revoke(String accessHash) {
    sessions.deleteById(accessHash);
  }

  /** Account erasure revokes every device's access and refresh session immediately. */
  public void revokeAccount(String account) {
    sessions.deleteByAccount(account);
  }
}
