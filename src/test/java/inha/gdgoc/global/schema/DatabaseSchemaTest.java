package inha.gdgoc.global.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 빈 PostgreSQL 에 database_schema.sql 을 넣고 Flyway 를 끝까지 돌린 뒤 엔티티와 맞는지 본다.
 *
 * <p>다른 테스트는 H2 에 엔티티로 표를 만들어 마이그레이션 SQL 을 한 번도 실행하지 않는다. 그래서 새 환경에서 서버가 뜨지 않는 것을 몰랐다. 스키마 불일치가 있으면
 * 컨텍스트가 뜨지 않아 이 테스트가 실패한다.
 *
 * <p>CI 가 SCHEMA_TEST_DB_URL 을 준다. 로컬에서는 비어 있는 PostgreSQL 의 주소를 주면 돈다.
 */
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "SCHEMA_TEST_DB_URL", matches = ".+")
@SpringBootTest(
    properties = {
      "spring.datasource.driver-class-name=org.postgresql.Driver",
      "spring.jpa.database=postgresql",
      "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
      "spring.jpa.hibernate.ddl-auto=validate",
      "spring.flyway.enabled=true",
      "spring.flyway.baseline-on-migrate=true",
      "spring.flyway.locations=classpath:db/migration"
    })
class DatabaseSchemaTest {

  private static final String URL = System.getenv("SCHEMA_TEST_DB_URL");
  private static final String USERNAME = System.getenv("SCHEMA_TEST_DB_USERNAME");
  private static final String PASSWORD = System.getenv("SCHEMA_TEST_DB_PASSWORD");

  @Autowired private JdbcTemplate jdbcTemplate;

  @DynamicPropertySource
  static void prepareDatabase(DynamicPropertyRegistry registry) throws SQLException {
    try (Connection connection = DriverManager.getConnection(URL, USERNAME, PASSWORD)) {
      requireEmpty(connection);
      ScriptUtils.executeSqlScript(connection, new FileSystemResource("database_schema.sql"));
    }
    registry.add("spring.datasource.url", () -> URL);
    registry.add("spring.datasource.username", () -> USERNAME);
    registry.add("spring.datasource.password", () -> PASSWORD);
  }

  @Test
  void 빈_DB_에서_모든_마이그레이션이_적용되고_엔티티와_맞는다() {
    Integer failed =
        jdbcTemplate.queryForObject(
            "select count(*) from flyway_schema_history where not success", Integer.class);
    Integer applied =
        jdbcTemplate.queryForObject(
            "select count(*) from flyway_schema_history where type = 'SQL'", Integer.class);

    assertThat(failed).isZero();
    assertThat(applied).isPositive();
  }

  @Test
  void 감사로그는_고치거나_지울_수_없다() {
    jdbcTemplate.update(
        "insert into audit_log(occurred_at, actor_name, action, endpoint, status)"
            + " values (now(), 'a', 'b', 'c', 200)");

    for (String change :
        List.of(
            "update audit_log set action = 'x'", "delete from audit_log", "truncate audit_log")) {
      assertThatThrownBy(() -> jdbcTemplate.execute(change)).hasMessageContaining("append-only");
    }
    assertThat(jdbcTemplate.queryForObject("select count(*) from audit_log", Integer.class))
        .isEqualTo(1);
  }

  /** 주소를 잘못 주어 쓰던 DB 에 스키마를 섞는 일을 막는다. */
  private static void requireEmpty(Connection connection) throws SQLException {
    try (ResultSet tables =
        connection
            .createStatement()
            .executeQuery(
                "select 1 from information_schema.tables where table_schema = 'public'")) {
      if (tables.next()) {
        throw new IllegalStateException("SCHEMA_TEST_DB_URL 은 비어 있는 DB 여야 합니다.");
      }
    }
  }
}
