package me.t0fig.fintracker.config;

import java.util.List;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.service.DemoService;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.UserService;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

  private final UserService userService;
  private final RepetitionService repetitionService;
  private final DemoService demoService;

  public WebConfig(
      @Lazy UserService userService,
      @Lazy RepetitionService repetitionService,
      @Lazy DemoService demoService) {
    this.userService = userService;
    this.repetitionService = repetitionService;
    this.demoService = demoService;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(new DemoAccessInterceptor(demoService)).addPathPatterns("/api/**");
  }

  @Override
  public void addFormatters(FormatterRegistry registry) {
    registry.addConverter(String.class, TransactionType.class, TransactionType::fromWire);
  }

  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(new AccountArgumentResolver(userService, repetitionService));
  }
}
