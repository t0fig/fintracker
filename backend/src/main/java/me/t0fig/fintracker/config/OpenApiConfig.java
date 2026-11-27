package me.t0fig.fintracker.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import java.beans.Introspector;
import java.util.List;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
public class OpenApiConfig {

  @Bean
  OpenAPI fintrackerOpenApi() {
    return new OpenAPI()
        .info(new Info().title("Fintracker API").version("1"))
        .servers(List.of(new Server().url("/")));
  }

  @Bean
  OperationCustomizer operationIdFromControllerAndMethod() {
    return (operation, handler) -> {
      String resource = handler.getBeanType().getSimpleName().replace("Controller", "");
      return operation.operationId(
          Introspector.decapitalize(resource)
              + StringUtils.capitalize(handler.getMethod().getName()));
    };
  }
}
