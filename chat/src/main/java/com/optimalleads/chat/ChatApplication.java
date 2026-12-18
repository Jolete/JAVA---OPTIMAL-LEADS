package com.optimalleads.chat;

import com.optimalleads.chat.infrastructure.persistence.conversation.entity.ConversationEntity;
import com.optimalleads.core.messaging.persistence.OutboxEvent;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.optimalleads")
@EntityScan(basePackageClasses = {ConversationEntity.class, OutboxEvent.class})
@EnableJpaRepositories(basePackageClasses = OutboxRepository.class)
@EnableScheduling
public class ChatApplication {
    public static void main(String[] args) {
        SpringApplication.run(ChatApplication.class, args);
    }
}
