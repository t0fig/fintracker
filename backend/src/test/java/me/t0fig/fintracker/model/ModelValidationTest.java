package me.t0fig.fintracker.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// Input is checked once, on the DTO it arrives in; a constraint on a model class is checked
// by nothing since the services stopped calling the validator.
class ModelValidationTest {

  @Test
  void modelClassesCarryNoBeanValidation() {
    List<String> annotated =
        List.of(
                Account.class,
                Category.class,
                RecurringTemplate.class,
                Repetition.class,
                Tag.class,
                Transaction.class,
                User.class)
            .stream()
            .flatMap(model -> Arrays.stream(model.getDeclaredFields()))
            .filter(ModelValidationTest::isConstrained)
            .map(field -> field.getDeclaringClass().getSimpleName() + "." + field.getName())
            .toList();

    assertThat(annotated).isEmpty();
  }

  private static boolean isConstrained(Field field) {
    return Arrays.stream(field.getDeclaredAnnotations())
        .map(Annotation::annotationType)
        .anyMatch(type -> type.getPackageName().startsWith("jakarta.validation"));
  }
}
