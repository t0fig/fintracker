package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

class MigrationV10IT {

  private static final Map<String, String> SEQUENCES =
      Map.of(
          "users", "users_seq",
          "accounts", "accounts_seq",
          "categories", "categories_seq",
          "tags", "tags_seq",
          "transactions", "transactions_seq",
          "repetitions", "repetitions_seq");

  private JdbcTemplate jdbc;
  private SingleConnectionDataSource dataSource;

  @BeforeEach
  void databaseAtV9WithAdvancedSequences() throws SQLException {
    String database = "v10_" + UUID.randomUUID().toString().replace("-", "");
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
    Flyway.configure().dataSource(dataSource).target("9").load().migrate();
    for (int i = 0; i < 3; i++) {
      Long user =
          jdbc.queryForObject(
              "insert into users (id, keycloak_id, username)"
                  + " values (nextval('users_seq'), 'kc-' || currval('users_seq'), 'jane')"
                  + " returning id",
              Long.class);
      Long account =
          jdbc.queryForObject(
              "insert into accounts (id, name, owner_id)"
                  + " values (nextval('accounts_seq'), 'Personal', ?) returning id",
              Long.class,
              user);
      jdbc.update(
          "insert into categories (id, account_id, name, group_name, kind, color, icon, position)"
              + " values (nextval('categories_seq'), ?, 'Rent', 'Housing', 'EXPENSE', 'INDIGO',"
              + " 'h', 0)",
          account);
      jdbc.update(
          "insert into tags (id, name, account_id) values (nextval('tags_seq'), 'home', ?)",
          account);
      jdbc.update(
          "insert into transactions (id, payee, memo, type, amount, date, account_id)"
              + " values (nextval('transactions_seq'), 'Landlord', '', 'EXPENSE', 800.00,"
              + " '2026-11-01', ?)",
          account);
      jdbc.update(
          "insert into repetitions (id, account_id, payee, memo, type, amount, start_date,"
              + " version, frequency_unit, frequency_value, end_type)"
              + " values (nextval('repetitions_seq'), ?, 'Landlord', '', 'EXPENSE', 800.00,"
              + " '2026-01-01', 0, 'monthly', 1, 'never')",
          account);
    }
    Flyway.configure().dataSource(dataSource).load().migrate();
  }

  @AfterEach
  void closeConnection() {
    dataSource.destroy();
  }

  @Test
  void everySequenceContinuesPastTheExistingIdsOfItsTable() {
    SEQUENCES.forEach((table, sequence) -> {
      Long highest = jdbc.queryForObject("select max(id) from " + table, Long.class);
      assertThat(nextval(sequence)).as(sequence).isGreaterThan(highest);
    });
  }

  @Test
  void everySequenceStepsByOne() {
    SEQUENCES
        .values()
        .forEach(sequence -> {
          long first = nextval(sequence);
          assertThat(nextval(sequence) - first).as(sequence).isEqualTo(1);
        });
  }

  private long nextval(String sequence) {
    return jdbc.queryForObject("select nextval(?::regclass)", Long.class, sequence);
  }
}
