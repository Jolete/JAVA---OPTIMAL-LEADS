package com.optimalleads.core.application.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = RequiredUuidValidator.class)
public @interface RequiredUuid {
    String message() default "Must be a non-empty UUID";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
