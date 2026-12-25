package com.traveljournal.common.security;

import static com.traveljournal.common.Data.*;

import com.fasterxml.jackson.databind.node.ObjectNode;
import io.jsonwebtoken.*;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 登录类操作需要原样重放令牌。使用独立的加密密钥把响应绑定到幂等记录。 */
@Component
public final class SessionResponseCache {

  private final SecretKey key;
  private final JwtParser parser;

  public SessionResponseCache(@Value("${SESSION_CACHE_KEY}") String secret) {
    byte[] bytes = Base64.getDecoder().decode(secret);
    if (bytes.length != 32) {
      throw new IllegalArgumentException(
        "SESSION_CACHE_KEY must encode 32 random bytes in Base64"
      );
    }
    key = new SecretKeySpec(bytes, "AES");
    parser = Jwts.parser().decryptWith(key).build();
  }

  public String seal(String requestKey, String response) {
    String encrypted = Jwts.builder()
      .subject(requestKey)
      .claim("response", response)
      .encryptWith(key, Jwts.ENC.A256GCM)
      .compact();
    return obj("sessionJwe", encrypted).toString();
  }

  public ObjectNode open(String requestKey, String cached) {
    String encrypted = parse(cached).path("sessionJwe").asText();
    // 不重放升级前的明文会话，或其他请求的响应。
    check(!encrypted.isBlank(), 10401);
    try {
      var claims = parser.parseEncryptedClaims(encrypted).getPayload();
      check(requestKey.equals(claims.getSubject()), 10401);
      return parse(claims.get("response", String.class));
    } catch (JwtException | IllegalArgumentException e) {
      throw new Fault(10401);
    }
  }
}
