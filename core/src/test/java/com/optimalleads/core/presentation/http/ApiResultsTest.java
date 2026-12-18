package com.optimalleads.core.presentation.http;

import static org.assertj.core.api.Assertions.assertThat;

import com.optimalleads.core.application.AppError;
import io.vavr.control.Either;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ApiResultsTest {
    @Test
    void mapsValidationErrorsToTheSharedStructuredResponse() {
        var result = ApiResults.toStructuredResponse(Either.left(List.of(
                new AppError(AppError.Kind.VALIDATION, "Size", "Too long", "title"),
                new AppError(AppError.Kind.VALIDATION, "NotBlank", "Required", "title"))));

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(result.getBody()).isEqualTo(new ApiResults.ValidationError(
                "title: Required, title: Too long",
                List.of(new ApiResults.FieldError("title", "NotBlank", "Required"),
                        new ApiResults.FieldError("title", "Size", "Too long"))));
    }

    @Test
    void includesStableCodeAndDetailForResourceErrors() {
        var result = ApiResults.toStructuredResponse(Either.left(List.of(
                AppError.notFound("lead.not_found", "Lead not found"))));

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(result.getBody()).isEqualTo(new ApiResults.ResourceError("lead.not_found", "Lead not found"));
    }
}
