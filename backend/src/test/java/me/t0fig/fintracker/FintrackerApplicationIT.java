package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import me.t0fig.fintracker.config.SchedulingConfig;
import me.t0fig.fintracker.controller.TransactionController;
import me.t0fig.fintracker.service.RepetitionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

class FintrackerApplicationIT extends AbstractPostgresIT {

  @Autowired private ApplicationContext context;

  @Test
  void theContextLoads() {
    assertThat(context.getBeanDefinitionCount()).isPositive();
  }

  @Test
  void theWebAndSchedulingLayersAreWired() {
    assertThat(context.getBean(TransactionController.class)).isNotNull();
    assertThat(context.getBean(RepetitionService.class)).isNotNull();
  }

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
    var jdbc = new org.springframework.jdbc.core.JdbcTemplate(context.getBean(DataSource.class));

    assertThat(
            jdbc.queryForList(
                "select version from flyway_schema_history where success", String.class))
        .contains("1");
  }
}
