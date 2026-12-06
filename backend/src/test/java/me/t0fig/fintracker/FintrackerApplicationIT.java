package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import me.t0fig.fintracker.config.SchedulingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

class FintrackerApplicationIT extends AbstractPostgresIT {

  @Autowired private ApplicationContext context;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void theRepetitionSchedulerIsOffDuringTests() {
    assertThat(context.getBeanNamesForType(SchedulingConfig.class)).isEmpty();
  }

  @Test
  void theDatasourcePointsAtTheContainer() throws Exception {
    try (var connection = context.getBean(DataSource.class).getConnection()) {
      assertThat(connection.getMetaData().getURL()).isEqualTo(POSTGRES.getJdbcUrl());
    }
  }

  @Test
  void theSchemaComesFromFlywayNotHibernate() {
    assertThat(
            jdbc.queryForList(
                "select version from flyway_schema_history where success", String.class))
        .containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14");
  }
}
