import com.fasterxml.jackson.databind.ObjectMapper;
import com.traveljournal.common.security.AccessTokens;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

class LocalUser {

  public static void main(String[] args) throws Exception {
    var config = new Properties();
    var file = Path.of("local.properties");
    if (Files.exists(file)) {
      try (var reader = Files.newBufferedReader(file)) {
        config.load(reader);
      }
    }
    String user = System.getenv().getOrDefault(
      "DB_USER",
      config.getProperty("DB_USER", "root")
    );
    String pw = System.getenv().getOrDefault(
      "DB_PASSWORD",
      config.getProperty("DB_PASSWORD")
    );
    if (pw == null) throw new IllegalStateException("DB_PASSWORD is missing");
    String secret = System.getenv().getOrDefault(
      "JWT_SECRET",
      config.getProperty("JWT_SECRET")
    );
    if (secret == null) throw new IllegalStateException(
      "JWT_SECRET is missing"
    );
    long expires = System.currentTimeMillis() / 1000 + 86400;
    var token = new AccessTokens(secret).issue(
      "idea_demo",
      "user",
      "idea-local",
      expires
    );
    try (
      var c = DriverManager.getConnection(
        "jdbc:mysql://127.0.0.1:3306/travel_journal_p0?allowPublicKeyRetrieval=true&useSSL=false",
        user,
        pw
      )
    ) {
      c.setAutoCommit(false);
      try (var st = c.createStatement()) {
        st.executeUpdate(
          "insert into tj_profile(owner_id,entity_id,trip_id,body) values('idea_demo','idea_demo','',JSON_OBJECT('accountId','idea_demo','profile',JSON_OBJECT('nickname','本地旅人','avatarMaterialId',null,'cloudSync',cast('false' as json),'trackConsent',cast('false' as json)),'replyStyle','warm','currentTripId',null,'acceptedAt',unix_timestamp(),'termsVersion','terms-v1','privacyVersion','privacy-v1','version',1)) on duplicate key update owner_id=owner_id"
        );
        st.executeUpdate(
          "delete from tj_session where account_id='idea_demo' and device='idea-local'"
        );
      }
      try (
        var st = c.prepareStatement(
          "insert into tj_session values(sha2(?,256),null,'idea_demo','idea-local','user',?,null)"
        )
      ) {
        st.setString(1, token);
        st.setLong(2, expires);
        st.executeUpdate();
      }
      c.commit();
    }
    Files.writeString(
      Path.of("http-client.private.env.json"),
      new ObjectMapper().writeValueAsString(
        Map.of("local", Map.of("access", token))
      )
    );
  }
}
