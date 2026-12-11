package com.optimalleads.saga;

import com.optimalleads.core.application.LoggingBehavior;
import com.optimalleads.core.application.RequestPipeline;
import com.optimalleads.core.application.ValidationBehavior;
import com.optimalleads.core.persistence.SpringUnitOfWork;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({SpringUnitOfWork.class, RequestPipeline.class, LoggingBehavior.class, ValidationBehavior.class})
public class SagaApplication {
    public static void main(String[] args) {
        SpringApplication.run(SagaApplication.class, args);
    }
}
