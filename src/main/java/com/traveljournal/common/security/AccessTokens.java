package com.traveljournal.common.security;

import static com.traveljournal.common.Data.*;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 只签发访问凭证。刷新凭证由服务端单独轮换。 */
@Component
public final class AccessTokens {

  private static final String ISSUER = "travel-journal";
  private final SecretKey key;
  private final JwtParser parser;

  public AccessTokens(@Value("${JWT_SECRET}") String secret) {
    byte[] bytes = Base64.getDecoder().decode(secret);
    if (bytes.length != 32) {
      throw new IllegalArgumentException(
        "JWT_SECRET must encode 32 random bytes in Base64"
      );
    }
    key = Keys.hmacShaKeyFor(bytes);
    parser = Jwts.parser()
      .verifyWith(key)
      .requireIssuer(ISSUER)
      .require("use", "access")
      .build();
  }

  public String issue(
    String account,
    String role,
    String device,
    long expires
  ) {
    return Jwts.builder()
      .issuer(ISSUER)
      .subject(account)
      .id(id())
      .issuedAt(new Date())
      .expiration(Date.from(Instant.ofEpochSecond(expires)))
      .claim("use", "access")
      .claim("role", role)
      .claim("device", hash(device))
      .signWith(key, Jwts.SIG.HS256)
      .compact();
  }

  public record Identity(String account, String role) {}

  public Identity verify(String token, String device) {
    check(token != null && !token.isBlank() && token.length() <= 4096, 10401);
    try {
      var signed = parser.parseSignedClaims(token);
      check(
        Jwts.SIG.HS256.getId().equals(signed.getHeader().getAlgorithm()),
        10401
      );
      Claims claims = signed.getPayload();
      String role = claims.get("role", String.class);
      check(
        claims.getExpiration() != null &&
          claims.getId() != null &&
          claims.getSubject() != null &&
          !claims.getSubject().isBlank() &&
          ("user".equals(role) || "guest".equals(role)) &&
          hash(device).equals(claims.get("device")),
        10401
      );
      return new Identity(claims.getSubject(), role);
    } catch (JwtException | IllegalArgumentException ex) {
      throw new Fault(10401);
    }
  }
}
