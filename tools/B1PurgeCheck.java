import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** Test helper: reports whether every row owned by a deleted account is physically gone. */
class B1PurgeCheck {
  static final String[] TABLES = {
    "tj_profile", "tj_consent", "tj_trip", "tj_budget", "tj_expense", "tj_message",
    "tj_record", "tj_receipt", "tj_journal", "tj_task", "tj_material", "tj_batch",
    "tj_finding", "tj_draft", "tj_sample", "tj_track", "tj_publication", "tj_post",
    "tj_reaction", "tj_report", "tj_plan", "tj_poi", "tj_command", "tj_upload",
    "tj_nav", "tj_preview", "tj_account_deletion"
  };

  public static void main(String[] args) throws Exception {
    var config = new Properties();
    try (var reader = Files.newBufferedReader(Path.of("local.properties"))) {
      config.load(reader);
    }
    var out = new LinkedHashMap<String, Object>();
    try (var c = DriverManager.getConnection(
        "jdbc:mysql://127.0.0.1:3306/travel_journal_p0?allowPublicKeyRetrieval=true&useSSL=false",
        config.getProperty("DB_USER", "root"), config.getProperty("DB_PASSWORD"))) {
      long owned = 0;
      var nonZero = new ArrayList<String>();
      for (String table : TABLES) {
        try (var ps = c.prepareStatement("SELECT COUNT(*) FROM " + table + " WHERE owner_id=?")) {
          ps.setString(1, args[0]);
          try (var rs = ps.executeQuery()) {
            rs.next();
            int n = rs.getInt(1);
            owned += n;
            if (n > 0) nonZero.add(table + ":" + n);
          }
        }
      }
      long accounts = 0, sessions = 0, challenges = 0;
      try (var ps = c.prepareStatement("SELECT COUNT(*) FROM tj_account WHERE account_id=?")) {
        ps.setString(1, args[0]); try (var rs = ps.executeQuery()) { rs.next(); accounts = rs.getLong(1); }
      }
      try (var ps = c.prepareStatement("SELECT COUNT(*) FROM tj_session WHERE account_id=?")) {
        ps.setString(1, args[0]); try (var rs = ps.executeQuery()) { rs.next(); sessions = rs.getLong(1); }
      }
      if (args.length > 1) {
        try (var ps = c.prepareStatement("SELECT COUNT(*) FROM tj_challenge WHERE phone=?")) {
          ps.setString(1, args[1]); try (var rs = ps.executeQuery()) { rs.next(); challenges = rs.getLong(1); }
        }
      }
      out.put("ownedRows", owned);
      out.put("remainingTables", nonZero);
      out.put("accountRows", accounts);
      out.put("sessionRows", sessions);
      out.put("challengeRows", challenges);
    }
    System.out.println(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(out));
  }
}
