package me.t0fig.fintracker.model.dto.validation;

import static java.lang.annotation.ElementType.ANNOTATION_TYPE;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import me.t0fig.fintracker.model.Transaction;

// The bounds are half a cent inside the limits because amounts are rounded HALF_UP to cents
// after this check, and the stored value is what must stay within them.
@NotNull(message = "Transaction amount is not provided!")
@DecimalMin(value = "0.005", message = "Transaction amount must be greater than 0!")
@DecimalMax(
    value = Transaction.MAX_AMOUNT_UNROUNDED,
    inclusive = false,
    message = "Transaction amount must be less than " + Transaction.MAX_AMOUNT + "!")
@Documented
@Constraint(validatedBy = {})
@Target({FIELD, METHOD, PARAMETER, ANNOTATION_TYPE})
@Retention(RUNTIME)
public @interface Amount {

  String message() default "";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
