package com.optimalleads.chat;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

class ProviderConfigurationTest {
    @Test
    void rejectsUnknownPersistenceProvider() {
        assertThatThrownBy(() -> application().run("--CHAT_PERSISTENCE_PROVIDER=unsupported"))
                .hasStackTraceContaining("persistence-unsupported.yml");
    }

    @Test
    void rejectsUnknownBrokerProvider() {
        assertThatThrownBy(() -> application().run(
                "--CHAT_PERSISTENCE_PROVIDER=memory",
                "--spring.datasource.url=jdbc:h2:mem:invalid-provider-test;MODE=MSSQLServer",
                "--optimalleads.messaging.provider=unsupported",
                "--optimalleads.outbox.enabled=false"))
                .hasStackTraceContaining("MessagePublisher");
    }

    private SpringApplicationBuilder application() {
        return new SpringApplicationBuilder(ChatApplication.class).web(WebApplicationType.NONE);
    }
}
