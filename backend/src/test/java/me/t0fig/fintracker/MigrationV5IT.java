package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import me.t0fig.fintracker.model.Category;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

class MigrationV5IT {

  private JdbcTemplate jdbc;
  private SingleConnectionDataSource dataSource;

  @BeforeEach
  void databaseAtV4() throws SQLException {
    String database = "v5_" + UUID.randomUUID().toString().replace("-", "");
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
    migrate("4");
    jdbc.update("insert into users (id, keycloak_id, username) values (1, 'kc-1', 'jane')");
    jdbc.update("insert into accounts (id, name, owner_id) values (1, 'MAIN', 1), (2, 'TRIP', 1)");
    jdbc.update("update users set current_account_id = 1 where id = 1");
    jdbc.update(
        "insert into transactions (id, name, description, category, amount, date, account_id)"
            + " values (1, 'REWE', 'weekly shop', 'EXPENSE', 58.10, '2026-11-17', 1),"
            + " (2, 'Employer', '', 'INCOME', 3200.00, '2026-11-01', 1)");
    jdbc.update("insert into tags (id, name, account_id) values (1, 'food', 1)");
    jdbc.update("insert into tag_transaction (tag_id, transaction_id) values (1, 1)");
  }

  private void migrate(String target) {
    Flyway.configure().dataSource(dataSource).target(target).load().migrate();
  }

  @AfterEach
  void closeConnection() {
    dataSource.destroy();
  }

  @Test
  void existingTransactionsKeepTheirValuesUnderTheNewNamesAndStartUncategorised() {
    migrate("5");

    assertThat(
            jdbc.query(
                "select payee, memo, type, amount, category_id from transactions order by id",
                (row, i) ->
                    tuple(
                        row.getString("payee"),
                        row.getString("memo"),
                        row.getString("type"),
                        row.getBigDecimal("amount").toPlainString(),
                        row.getObject("category_id"))))
        .containsExactly(
            tuple("REWE", "weekly shop", "EXPENSE", "58.10", null),
            tuple("Employer", "", "INCOME", "3200.00", null));
    assertThat(jdbc.queryForObject("select count(*) from tag_transaction", Integer.class)).isOne();
  }

  @Test
  void everyExistingAccountEndsWithTheDefaultCategoriesAndDollars() {
    migrate("6");

    List<Object> expected =
        Category.defaults().stream()
            .map(c ->
                (Object)
                    tuple(
                        c.getName(),
                        c.getGroupName(),
                        c.getKind().name(),
                        c.getColor().name(),
                        c.getIcon(),
                        c.getPosition()))
            .toList();
    for (long account : List.of(1L, 2L)) {
      assertThat(
              jdbc.query(
                  "select name, group_name, kind, color, icon, position from categories"
                      + " where account_id = ? order by position",
                  (row, i) ->
                      (Object)
                          tuple(
                              row.getString("name"),
                              row.getString("group_name"),
                              row.getString("kind"),
                              row.getString("color"),
                              row.getString("icon"),
                              row.getInt("position")),
                  account))
          .containsExactlyElementsOf(expected);
    }
    assertThat(jdbc.queryForList("select distinct currency from accounts", String.class))
        .containsExactly("USD");
  }

  @Test
  void anAccountWithItsOwnTransfersCategoryKeepsItAndGetsNoSecond() {
    migrate("5");
    jdbc.update(
        "insert into categories (id, account_id, name, group_name, kind, color, icon, position)"
            + " values (9000, 2, 'Transfers', 'Mine', 'EXPENSE', 'RED', 'x', 99)");

    migrate("6");

    assertThat(
            jdbc.queryForList(
                "select group_name || ' ' || kind from categories"
                    + " where name = 'Transfers' order by account_id",
                String.class))
        .containsExactly("Other TRANSFER", "Mine EXPENSE");
  }

  @Test
  void deletingACategoryLeavesItsTransactionsUncategorised() {
    migrate("5");
    Long groceries =
        jdbc.queryForObject(
            "select id from categories where account_id = 1 and name = 'Groceries'", Long.class);
    jdbc.update("update transactions set category_id = ? where id = 1", groceries);

    jdbc.update("delete from categories where id = ?", groceries);

    assertThat(
            jdbc.queryForObject(
                "select count(*) from transactions where id = 1 and category_id is null",
                Integer.class))
        .isOne();
  }
}
