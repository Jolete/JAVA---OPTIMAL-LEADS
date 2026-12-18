package com.optimalleads.core.application.validation;

import com.optimalleads.core.domain.Identifiers;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class RequiredUuidValidator implements ConstraintValidator<RequiredUuid, String> {
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return Identifiers.isValidUuid(value);
    }
}
