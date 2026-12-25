import com.fasterxml.jackson.databind.*;
import java.nio.file.*;
import java.sql.*;

class Database {

  public static void main(String[] args) throws Exception {
    var config = new java.util.Properties();
    var file = Path.of("local.properties");
    if (Files.exists(file)) {
      try (var reader = Files.newBufferedReader(file)) {
        config.load(reader);
      }
    }
    String user = System.getenv().getOrDefault("DB_USER", config.getProperty("DB_USER", "root"));
    String pw = System.getenv().getOrDefault("DB_PASSWORD", config.getProperty("DB_PASSWORD"));
    if (pw == null) throw new IllegalStateException("DB_PASSWORD is missing");
    try (
      var c = DriverManager.getConnection(
        "jdbc:mysql://127.0.0.1:3306/?allowPublicKeyRetrieval=true&useSSL=false",
        user,
        pw
      );
      var st = c.createStatement()
    ) {
      for (String arg : args)
        for (String sql : Files.readString(Path.of(arg)).split(";"))
          if (!sql.isBlank()) st.execute(sql);
      var rs = st.executeQuery(
        "select table_schema,count(*) from information_schema.tables where table_schema='travel_journal_p0' group by table_schema"
      );
      while (rs.next())
        System.out.println(rs.getString(1) + " " + rs.getInt(2));
    }
  }
}
