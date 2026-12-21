package com.optimalleads.saga;

import com.optimalleads.core.application.LoggingBehavior;
import com.optimalleads.core.application.ValidationBehavior;
import com.optimalleads.core.application.mediator.PipelinrConfiguration;
import com.optimalleads.core.persistence.SpringUnitOfWork;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({SpringUnitOfWork.class, LoggingBehavior.class, ValidationBehavior.class, PipelinrConfiguration.class})
public class SagaApplication {
    public static void main(String[] args) {
        SpringApplication.run(SagaApplication.class, args);
    }
}
