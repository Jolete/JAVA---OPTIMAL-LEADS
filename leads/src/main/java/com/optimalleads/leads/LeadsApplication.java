package com.optimalleads.leads;

import com.optimalleads.leads.infrastructure.persistence.lead.entity.LeadEntity;
import com.optimalleads.core.messaging.persistence.OutboxEvent;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.optimalleads")
@EntityScan(basePackageClasses = {LeadEntity.class, OutboxEvent.class})
@EnableJpaRepositories(basePackageClasses = OutboxRepository.class)
@EnableScheduling
public class LeadsApplication {
    public static void main(String[] args) {
        SpringApplication.run(LeadsApplication.class, args);
    }
}
