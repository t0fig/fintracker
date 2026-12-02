package me.t0fig.fintracker.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.parameters.PathParameter;
import io.swagger.v3.oas.models.servers.Server;
import java.beans.Introspector;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

@Configuration
public class OpenApiConfig {

  static {
    SpringDocUtils.getConfig().addRequestWrapperToIgnore(Account.class);
  }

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

  @Bean
  OpenApiCustomizer accountPathParameter() {
    String name = AccountArgumentResolver.ACCOUNT_ID;
    return openApi ->
        openApi
            .getPaths()
            .forEach((path, item) -> {
              if (!path.contains("{" + name + "}")) {
                return;
              }
              item.readOperations()
                  .forEach(operation -> {
                    boolean declared =
                        operation.getParameters() != null
                            && operation.getParameters().stream()
                                .anyMatch(parameter -> name.equals(parameter.getName()));
                    if (!declared) {
                      operation.addParametersItem(
                          new PathParameter()
                              .name(name)
                              .description("An account of the signed-in user")
                              .schema(new IntegerSchema().format("int64")));
                    }
                  });
            });
  }
}
