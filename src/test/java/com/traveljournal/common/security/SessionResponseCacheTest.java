package com.traveljournal.common.security;

import static org.junit.jupiter.api.Assertions.*;

import com.traveljournal.common.Data;
import io.jsonwebtoken.Jwts;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class SessionResponseCacheTest {

  private final SessionResponseCache cache = new SessionResponseCache(
    Base64.getEncoder().encodeToString(
      Jwts.ENC.A256GCM.key().build().getEncoded()
    )
  );

  @Test
  void replaysOnlyForOriginalRequest() {
    var data = Data.obj(
      "accessToken",
      "test-access",
      "refreshToken",
      "test-refresh"
    );
    String cached = cache.seal("first", data.toString());
    assertFalse(cached.contains("test-access"));
    assertFalse(cached.contains("test-refresh"));
    assertEquals(data, cache.open("first", cached));
    assertThrows(Data.Fault.class, () -> cache.open("other", cached));
  }

  @Test
  void rejectsLegacyPlaintext() {
    assertThrows(Data.Fault.class, () ->
      cache.open("first", "{\"accessToken\":\"legacy\"}")
    );
  }
}
