package me.t0fig.fintracker.config;

import me.t0fig.fintracker.model.TransactionType;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

  @Override
  public void addFormatters(FormatterRegistry registry) {
    registry.addConverter(String.class, TransactionType.class, TransactionType::fromWire);
  }
}
