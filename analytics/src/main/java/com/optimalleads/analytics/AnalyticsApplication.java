package com.optimalleads.analytics;

import com.optimalleads.core.application.LoggingBehavior;
import com.optimalleads.core.application.RequestPipeline;
import com.optimalleads.core.application.ValidationBehavior;
import com.optimalleads.core.application.mediator.PipelinrConfiguration;
import com.optimalleads.core.application.mediator.RequestPipelineMiddleware;
import com.optimalleads.core.persistence.SpringUnitOfWork;
import com.optimalleads.core.presentation.http.ApiExceptionHandler;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({SpringUnitOfWork.class, ApiExceptionHandler.class, RequestPipeline.class,
        LoggingBehavior.class, ValidationBehavior.class, PipelinrConfiguration.class,
        RequestPipelineMiddleware.class})
public class AnalyticsApplication {
    public static void main(String[] args) {
        SpringApplication.run(AnalyticsApplication.class, args);
    }
}
