package com.optimalleads.chat.infrastructure.messaging.memory;

import com.optimalleads.core.messaging.port.MessagePublisher;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "optimalleads.messaging.provider", havingValue = "memory")
public class InMemoryOutboxPublisher implements MessagePublisher {
    private static final Logger log = LoggerFactory.getLogger(InMemoryOutboxPublisher.class);
    public record PublishedMessage(String key, String body) {}

    private final ConcurrentLinkedQueue<PublishedMessage> messages = new ConcurrentLinkedQueue<>();

    public InMemoryOutboxPublisher() {
        log.warn("In-memory broker is volatile and cannot deliver events to other processes");
    }

    @Override
    public void publish(String key, String body) {
        messages.add(new PublishedMessage(key, body));
    }

    public List<PublishedMessage> published() {
        return List.copyOf(messages);
    }
}
