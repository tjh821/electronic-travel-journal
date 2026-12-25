package com.traveljournal.user.service;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.traveljournal.common.Data;
import com.traveljournal.user.entity.AccountEntity;
import com.traveljournal.user.entity.ChallengeEntity;
import com.traveljournal.user.mapper.AccountMapper;
import com.traveljournal.user.mapper.ChallengeMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;

/**
 * 14.2 / 14.3 正式账号登录（B1 的接口）。
 *
 * <p>短信通道未接入时，本地联调可通过 AUTH_DEV_FIXED_CODE 显式启用固定验证码替身；
 * 未配置时按服务暂不可用处理，不会隐式回退到固定码，生产环境禁止启用。
 */
@Service
public class LoginService {

  private static final Logger log = LoggerFactory.getLogger(LoginService.class);

  static final long CODE_TTL = 300;
  static final long RESEND_COOLDOWN = 60;
  static final int MAX_ATTEMPTS = 5;
  private static final String TERMS_VERSION = "terms-v1";
  private static final String PRIVACY_VERSION = "privacy-v1";

  private final ChallengeMapper challenges;
  private final AccountMapper accounts;
  private final SessionService sessions;
  private final ChallengeFailureRecorder failures;
  private final String fixedCode;

  public LoginService(
    ChallengeMapper challenges,
    AccountMapper accounts,
    SessionService sessions,
    ChallengeFailureRecorder failures,
    @Value("${auth.dev.fixed-code:}") String fixedCode,
    Environment env
  ) {
    this.challenges = challenges;
    this.accounts = accounts;
    this.sessions = sessions;
    this.failures = failures;
    String code = fixedCode == null ? "" : fixedCode.trim();
    if (!code.isEmpty()) {
      if (!code.matches("\\d{6}")) {
        throw new IllegalStateException("auth.dev.fixed-code 必须是 6 位数字");
      }
      if (env.acceptsProfiles(Profiles.of("prod"))) {
        throw new IllegalStateException("固定验证码仅允许用于开发联调环境");
      }
      log.warn(
        "开发固定验证码已启用（AUTH_DEV_FIXED_CODE），仅限本地联调；生产环境必须关闭并接入短信服务"
      );
    }
    this.fixedCode = code;
  }

  public ObjectNode sendCode(Data c) {
    if (fixedCode.isEmpty()) throw new Fault(10503);
    String phone = normalizePhone(c.body.path("phone").asText());
    String purpose = c.body.path("purpose").asText();
    long now = now();
    long wait = Math.max(
      cooldown(challenges.lastCreatedAtByPhone(phone, purpose), now),
      cooldown(challenges.lastCreatedAtByDevice(c.device, purpose), now)
    );
    if (wait > 0) throw new Fault(10003, (int) wait);
    String challengeId = id();
    long expireAt = now + CODE_TTL;
    var challenge = new ChallengeEntity();
    challenge.challengeId = challengeId;
    challenge.phone = phone;
    challenge.purpose = purpose;
    challenge.codeHash = hash(challengeId + ":" + fixedCode);
    challenge.device = c.device;
    challenge.expires = expireAt;
    challenge.attempts = 0;
    challenge.createdAt = now;
    challenges.insert(challenge);
    return obj(
      "challengeId",
      challengeId,
      "expireAt",
      expireAt,
      "retryAfterSec",
      (int) RESEND_COOLDOWN
    );
  }

  public ObjectNode verifyLogin(Data c) {
    JsonNode consent = c.body.path("consent");
    String terms = consent.path("termsVersion").asText();
    String privacy = consent.path("privacyVersion").asText();
    check(
      "confirmed".equals(consent.path("decision").asText()) &&
        TERMS_VERSION.equals(terms) &&
        PRIVACY_VERSION.equals(privacy),
      40002
    );
    String challengeId = c.body.path("challengeId").asText();
    String code = c.body.path("code").asText();
    long now = now();
    var challenge = challenges.selectById(challengeId);
    check(
      challenge != null &&
        "login".equals(challenge.purpose) &&
        challenge.consumedAt == null &&
        challenge.expires > now &&
        challenge.attempts != null &&
        challenge.attempts < MAX_ATTEMPTS,
      40001
    );
    String expected = hash(challengeId + ":" + code);
    boolean matches = MessageDigest.isEqual(
      expected.getBytes(StandardCharsets.UTF_8),
      challenge.codeHash.getBytes(StandardCharsets.UTF_8)
    );
    if (!matches) {
      failures.record(challengeId, now);
      throw new Fault(40001);
    }
    check(challenges.consume(challengeId, now, MAX_ATTEMPTS) == 1, 40001);
    var fresh = new AccountEntity();
    fresh.accountId = "u_" + id();
    fresh.phone = challenge.phone;
    fresh.createdAt = now;
    boolean isNew = accounts.insertIgnore(fresh) == 1;
    var account = accounts.lockByPhone(challenge.phone);
    check(account != null, 10500);
    c.user = account.accountId;
    if (isNew) {
      c.put(
        "profile",
        account.accountId,
        "",
        defaultProfile(account.accountId, terms, privacy, now)
      );
    }
    var record = ((ObjectNode) consent).deepCopy();
    record.put("acceptedAt", now);
    c.put("consent", id(), "", record);
    return sessions.issue(account.accountId, c.device, false, isNew);
  }

  private static String normalizePhone(String raw) {
    String phone = raw == null ? "" : raw.replaceAll("[\\s\\-()]", "");
    check(phone.matches("\\+\\d{6,19}"), 10001);
    return phone;
  }

  private static long cooldown(Long last, long now) {
    if (last == null) return 0;
    long wait = RESEND_COOLDOWN - (now - last);
    if (wait <= 0) return 0;
    return Math.min(wait, RESEND_COOLDOWN);
  }

  private static ObjectNode defaultProfile(
    String accountId,
    String terms,
    String privacy,
    long acceptedAt
  ) {
    var prefs = obj(
      "nickname",
      "旅行者",
      "cloudSync",
      false,
      "trackConsent",
      false
    );
    prefs.putNull("avatarMaterialId");
    var v = obj(
      "accountId",
      accountId,
      "replyStyle",
      "warm",
      "acceptedAt",
      acceptedAt,
      "termsVersion",
      terms,
      "privacyVersion",
      privacy,
      "version",
      1
    );
    v.set("profile", prefs);
    v.putNull("currentTripId");
    return v;
  }
}
