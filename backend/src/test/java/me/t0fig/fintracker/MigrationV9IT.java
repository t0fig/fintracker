package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

class MigrationV9IT {

  private JdbcTemplate jdbc;
  private SingleConnectionDataSource dataSource;

  @BeforeEach
  void databaseAtV8() throws SQLException {
    String database = "v9_" + UUID.randomUUID().toString().replace("-", "");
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
    Flyway.configure().dataSource(dataSource).target("8").load().migrate();
    jdbc.update("insert into users (id, keycloak_id, username) values (1, 'kc-1', 'jane')");
    jdbc.update("insert into accounts (id, name, owner_id) values (1, 'Personal', 1)");
    jdbc.update(
        "insert into categories (id, account_id, name, group_name, kind, color, icon, position)"
            + " values (7, 1, 'Rent', 'Housing', 'EXPENSE', 'INDIGO', 'h', 0)");
    jdbc.update("insert into tags (id, name, account_id) values (3, 'home', 1), (4, 'food', 1)");
    jdbc.update(
        "insert into transactions (id, payee, memo, type, amount, date, account_id, category_id)"
            + " values (10, 'Landlord', 'flat', 'EXPENSE', 800.00, '2026-01-01', null, 7),"
            + " (11, 'Landlord', 'flat', 'EXPENSE', 800.00, '2026-11-01', 1, 7),"
            + " (12, 'Market', '', 'EXPENSE', 12.00, '2026-11-02', 1, null)");
    jdbc.update(
        "insert into tag_transaction (tag_id, transaction_id) values (3, 10), (3, 11), (4, 12)");
    jdbc.update(
        "insert into repetitions (id, account_id, transaction_id, start_date,"
            + " last_occurrence_date, version, frequency_unit, frequency_value, end_type)"
            + " values (20, 1, 10, '2026-01-01', '2026-11-01', 3, 'monthly', 1, 'never')");
    Flyway.configure().dataSource(dataSource).load().migrate();
  }

  @AfterEach
  void closeConnection() {
    dataSource.destroy();
  }

  @Test
  void aRecurringItemKeepsItsTemplateAndTagsOnItsOwnRow() {
    assertThat(
            jdbc.query(
                "select payee, memo, type, amount, category_id, start_date, version"
                    + " from repetitions",
                (row, i) ->
                    tuple(
                        row.getString("payee"),
                        row.getString("memo"),
                        row.getString("type"),
                        row.getBigDecimal("amount").toPlainString(),
                        row.getLong("category_id"),
                        row.getString("start_date"),
                        row.getLong("version"))))
        .containsExactly(tuple("Landlord", "flat", "EXPENSE", "800.00", 7L, "2026-01-01", 3L));
    assertThat(jdbc.queryForList("select tag_id from repetition_tags", Long.class))
        .containsExactly(3L);
  }

  @Test
  void onlyTheTemplateLeavesTheLedgerAndEveryTransactionHasAnAccount() {
    assertThat(jdbc.queryForList("select id from transactions order by id", Long.class))
        .containsExactly(11L, 12L);
    assertThat(
            jdbc.queryForList(
                "select tag_id || ':' || transaction_id from tag_transaction order by 1",
                String.class))
        .containsExactly("3:11", "4:12");
    assertThatThrownBy(() ->
            jdbc.update(
                "insert into transactions (id, payee, memo, type, amount, date)"
                    + " values (13, 'x', '', 'EXPENSE', 1.00, '2026-11-03')"))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void deletingTheItemOrItsCategoryOrTagLeavesNothingBehind() {
    jdbc.update("delete from categories where id = 7");
    assertThat(jdbc.queryForObject("select category_id from repetitions", Long.class)).isNull();

    jdbc.update("delete from tags where id = 3");
    assertThat(jdbc.queryForObject("select count(*) from repetition_tags", Integer.class)).isZero();

    jdbc.update("insert into repetition_tags (repetition_id, tag_id) values (20, 4)");
    jdbc.update("delete from repetitions where id = 20");
    assertThat(jdbc.queryForObject("select count(*) from repetition_tags", Integer.class)).isZero();
    assertThat(jdbc.queryForObject("select count(*) from transactions", Integer.class))
        .isEqualTo(2);
  }
}
