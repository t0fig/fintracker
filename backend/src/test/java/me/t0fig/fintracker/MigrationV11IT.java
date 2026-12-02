package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

class MigrationV11IT {

  private JdbcTemplate jdbc;
  private SingleConnectionDataSource dataSource;

  @BeforeEach
  void databaseAtV10() throws SQLException {
    String database = "v11_" + UUID.randomUUID().toString().replace("-", "");
    try (Connection admin =
        DriverManager.getConnection(
            AbstractPostgresIT.POSTGRES.getJdbcUrl(),
            AbstractPostgresIT.POSTGRES.getUsername(),
            AbstractPostgresIT.POSTGRES.getPassword())) {
      admin.createStatement().execute("create database " + database);
    }
    String url =
        AbstractPostgresIT.POSTGRES
            .getJdbcUrl()
            .replace("/" + AbstractPostgresIT.POSTGRES.getDatabaseName(), "/" + database);
    dataSource =
        new SingleConnectionDataSource(
            url,
            AbstractPostgresIT.POSTGRES.getUsername(),
            AbstractPostgresIT.POSTGRES.getPassword(),
            true);
    jdbc = new JdbcTemplate(dataSource);
    Flyway.configure().dataSource(dataSource).target("10").load().migrate();
    jdbc.update("insert into users (id, keycloak_id, username) values (1, 'kc-1', 'jane')");
    jdbc.update("insert into accounts (id, name, owner_id) values (1, 'Personal', 1)");
    jdbc.update(
        "insert into repetitions (id, account_id, payee, memo, type, amount, start_date,"
            + " last_occurrence_date, version, frequency_unit, frequency_value, end_type)"
            + " values (20, 1, 'Rent', '', 'EXPENSE', 800.00, '2026-01-01', '2026-11-01', 3,"
            + " 'monthly', 1, 'never'),"
            + " (21, 1, 'Gym', '', 'EXPENSE', 30.00, '2027-01-15', null, 0,"
            + " 'monthly', 1, 'never')");
    Flyway.configure().dataSource(dataSource).load().migrate();
  }

  @AfterEach
  void closeConnection() {
    dataSource.destroy();
  }

  @Test
  void everyItemStartsFromTheEarliestDayItCouldBeDue() {
    assertThat(
            jdbc.queryForList(
                "select id || ' ' || next_due_date from repetitions order by id", String.class))
        .containsExactly("20 2026-11-02", "21 2027-01-15");
  }

  @Test
  void theVersionIsLeftAlone() {
    assertThat(jdbc.queryForObject("select version from repetitions where id = 20", Long.class))
        .isEqualTo(3);
  }
}
