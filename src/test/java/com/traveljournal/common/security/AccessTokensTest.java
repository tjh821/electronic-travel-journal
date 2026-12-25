package com.traveljournal.common.security;

import static org.junit.jupiter.api.Assertions.*;

import com.traveljournal.common.Data;
import io.jsonwebtoken.Jwts;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class AccessTokensTest {

  private static AccessTokens newSigner() {
    return new AccessTokens(
      Base64.getEncoder().encodeToString(
        Jwts.SIG.HS256.key().build().getEncoded()
      )
    );
  }

  private final AccessTokens tokens = newSigner();

  private void rejected(String token, String device) {
    var error = assertThrows(Data.Fault.class, () ->
      tokens.verify(token, device)
    );
    assertEquals(10401, error.code);
  }

  @Test
  void acceptsSignedAccessAndGeneratesUniqueIds() {
    long expiry = Data.now() + 900;
    String token = tokens.issue("a1", "user", "phone", expiry);
    assertEquals(
      new AccessTokens.Identity("a1", "user"),
      tokens.verify(token, "phone")
    );
    assertNotEquals(token, tokens.issue("a1", "user", "phone", expiry));
  }

  @Test
  void rejectsWrongDevice() {
    rejected(
      tokens.issue("guest1", "guest", "phone", Data.now() + 900),
      "tablet"
    );
  }

  @Test
  void rejectsExpiredAccess() {
    rejected(tokens.issue("a1", "user", "phone", Data.now() - 60), "phone");
  }

  @Test
  void rejectsOtherSigners() {
    rejected(
      newSigner().issue("a1", "user", "phone", Data.now() + 900),
      "phone"
    );
  }

  @Test
  void rejectsInvalidInput() {
    rejected("", "phone");
    rejected("old-token", "phone");
    rejected(null, "phone");
  }
}
