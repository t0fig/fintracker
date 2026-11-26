package me.t0fig.fintracker.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

  @Bean
  public Clock clock(@Value("${fintracker.zone:}") String zone) {
    return zone.isBlank() ? Clock.systemDefaultZone() : Clock.system(ZoneId.of(zone));
  }
}
