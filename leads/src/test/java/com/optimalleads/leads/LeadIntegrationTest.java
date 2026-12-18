package com.optimalleads.leads;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import an.awesome.pipelinr.Pipeline;
import com.optimalleads.core.application.AppError;
import com.optimalleads.core.messaging.OutboxDispatcher;
import com.optimalleads.core.messaging.persistence.OutboxRepository;
import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.query.PageRequest;
import com.optimalleads.core.application.query.QuerySpecification;
import com.optimalleads.leads.domain.lead.Lead;
import com.optimalleads.leads.domain.lead.LeadId;
import com.optimalleads.leads.application.command.ChangeLeadStageCommand;
import com.optimalleads.leads.application.command.CreateLeadCommand;
import com.optimalleads.leads.application.command.DeleteLeadCommand;
import com.optimalleads.leads.application.command.UpdateLeadCommand;
import com.optimalleads.leads.application.query.GetLeadQuery;
import com.optimalleads.leads.application.query.ListLeadsQuery;
import com.optimalleads.leads.infrastructure.messaging.rabbitmq.publisher.RabbitOutboxPublisher;
import com.optimalleads.leads.infrastructure.persistence.lead.entity.LeadEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.vavr.control.Either;
import jakarta.persistence.EntityNotFoundException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.support.JpaRepositoryImplementation;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leads;MODE=MSSQLServer;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.rabbitmq.username=test",
        "spring.rabbitmq.password=test",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.optimalleads.leads.LeadIntegrationTest$SqlCapture",
        "optimalleads.outbox.enabled=false"
})
@AutoConfigureMockMvc
class LeadIntegrationTest {
    public record LeadName(String name) {}
    public record InvalidProjection(List<String> notes) {}

    public static class SqlCapture implements StatementInspector {
        static final List<String> statements = new CopyOnWriteArrayList<>();

        @Override
        public String inspect(String sql) {
            statements.add(sql);
            return sql;
        }
    }

    @Autowired Pipeline pipeline;
    LeadPipelineClient commands;
    @Autowired AggregateRepository<Lead, LeadId> leads;
    @Autowired JpaRepositoryImplementation<LeadEntity, String> persistedLeads;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired ApplicationContext context;
    @Autowired OutboxDispatcher dispatcher;
    @MockitoSpyBean OutboxRepository outbox;
    @MockitoBean RabbitOutboxPublisher publisher;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper objectMapper;

    @BeforeEach
    void clear() {
        commands = new LeadPipelineClient();
        outbox.deleteAll();
        persistedLeads.deleteAll();
    }

    @Test
    void replayOfConversationDoesNotCreateDuplicateLeadOrEvent() {
        Lead first = commands.create("Lead from conversation: Hola", "flow", "conversation-1").get();
        Lead replay = commands.create("Lead from conversation: Hola", "flow", "conversation-1").get();
        assertThat(replay.getId()).isEqualTo(first.getId());
        assertThat(persistedLeads.count()).isEqualTo(1);
        assertThat(outbox.count()).isEqualTo(1);
    }

    @Test
    void generatedLeadPreservesMaximumTitleAndCanBeUpdated() throws Exception {
        String title = "a".repeat(100);
        String name = "Lead from conversation: " + title;
        String body = objectMapper.writeValueAsString(Map.of("conversation_id", "conversation-2", "title", title));
        mvc.perform(post("/internal/leads/from-conversation").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name));
        Lead lead = leads.findAll().getFirst();
        String update = objectMapper.writeValueAsString(Map.of("name", name, "stage", "qualified"));
        mvc.perform(put("/leads/{id}", lead.getId().toString()).contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.stage").value("qualified"));
    }

    @Test
    void rejectsTitlesOverLimitAndLongManualNames() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "conversation_id", "conversation-3", "title", "a".repeat(101)));
        mvc.perform(post("/internal/leads/from-conversation").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnprocessableEntity());
        String manual = objectMapper.writeValueAsString(Map.of("name", "a".repeat(101)));
        mvc.perform(post("/leads").contentType(MediaType.APPLICATION_JSON).content(manual))
                .andExpect(status().isUnprocessableEntity());
        assertThat(persistedLeads.count()).isZero();
        assertThat(outbox.count()).isZero();
    }

    @Test
    void invalidStageDoesNotChangeLeadOrCreateEvent() {
        Lead lead = commands.create("Test", null, null).get();
        assertThat(commands.changeStage(lead.getId().toString(), "unknown", null).isLeft()).isTrue();
        assertThat(commands.get(lead.getId().toString()).get().getStage()).isEqualTo("new");
        assertThat(outbox.count()).isEqualTo(1);
    }

    @Test
    void invalidDomainUpdateDoesNotPartiallyChangeLead() {
        Lead lead = new Lead("Original", null);
        lead.update("Original", null, List.of("existing"));
        assertThatThrownBy(() -> lead.update("Changed", "invalid", List.of("new")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(lead.getName()).isEqualTo("Original");
        assertThat(lead.getStage()).isEqualTo("new");
        assertThat(lead.getNotes()).containsExactly("existing");
    }

    @Test
    void outboxEndpointsRemainAvailable() throws Exception {
        commands.create("Test", null, null);
        mvc.perform(get("/outbox"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].event_name").value("LeadCreated"));
        mvc.perform(post("/outbox/flush"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(1));
    }

    @Test
    void configuredConcurrentDispatchersPublishEachPendingEventOnce() throws Exception {
        commands.create("Concurrent dispatch", null, null);
        var barrier = new CyclicBarrier(2);
        var pending = outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();
        doAnswer(invocation -> {
            barrier.await(20, TimeUnit.SECONDS);
            return pending;
        }).when(outbox).findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();

        var second = context.getAutowireCapableBeanFactory().createBean(OutboxDispatcher.class);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var one = executor.submit(dispatcher::flush);
            var two = executor.submit(second::flush);
            assertThat(one.get(30, TimeUnit.SECONDS) + two.get(30, TimeUnit.SECONDS)).isEqualTo(1);
            verify(publisher, times(1)).publish(anyString(), anyString());
            reset(outbox);
            assertThat(outbox.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()).isEmpty();
        } finally {
            reset(outbox);
            executor.shutdownNow();
        }
    }

    @Test
    void specificationsComposeFiltersAndEscapeWildcards() {
        commands.create("A% literal", null, null);
        commands.create("A_ literal", null, null);
        commands.create("A\\ literal", null, null);
        Lead other = commands.create("A different", null, null).get();
        commands.changeStage(other.getId().toString(), "qualified", null);
        assertThat(commands.list("%", "new").get()).extracting(Lead::getName).containsExactly("A% literal");
        assertThat(commands.list("_", "new").get()).extracting(Lead::getName).containsExactly("A_ literal");
        assertThat(commands.list("\\", "new").get()).extracting(Lead::getName).containsExactly("A\\ literal");
        assertThat(commands.list("a", "qualified").get()).extracting(Lead::getName).containsExactly("A different");
    }

    @Test
    void genericSpecificationsSupportOrAndRejectUnmappedFields() {
        commands.create("First", null, null);
        Lead second = commands.create("Second", null, null).get();
        commands.changeStage(second.getId().toString(), "qualified", null);

        var either = QuerySpecification.<Lead>equal("name", "First")
                .or(QuerySpecification.equal("stage", "qualified"));
        assertThat(leads.findAll(either)).extracting(Lead::getName).containsExactlyInAnyOrder("First", "Second");
        assertThat(leads.findAll(either.and(QuerySpecification.equal("stage", "qualified"))))
                .extracting(Lead::getName).containsExactly("Second");
        assertThatThrownBy(() -> leads.findAll(QuerySpecification.equal("unknown", "value")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown");
    }

    @Test
    void specificationsFindByIdAndReturnFirstRatherThanRequiringUniqueResults() {
        Lead first = commands.create("First", null, null).get();
        Lead second = commands.create("Second", null, null).get();

        assertThat(leads.firstOrDefault(QuerySpecification.byId(first.getId())))
                .get().extracting(Lead::getId).isEqualTo(first.getId());
        assertThat(leads.firstOrDefault(QuerySpecification.byId(LeadId.newId()))).isEmpty();
        assertThat(leads.firstOrDefault(QuerySpecification.equal("stage", "new")))
                .get().extracting(Lead::getId).isIn(first.getId(), second.getId());
        assertThat(leads.singleOrDefault(QuerySpecification.byId(first.getId())))
                .get().extracting(Lead::getId).isEqualTo(first.getId());
        assertThatThrownBy(() -> leads.singleOrDefault(QuerySpecification.equal("stage", "new")))
                .isInstanceOf(IncorrectResultSizeDataAccessException.class);
    }

    @Test
    void projectionsSelectOnlyRequestedColumnsAndSupportSpecificationsAndPages() {
        Lead first = commands.create("First", null, null).get();
        commands.create("Second", null, null);
        var all = QuerySpecification.<Lead>equal("stage", "new");
        var onlyFirst = QuerySpecification.<Lead, LeadId>byId(first.getId());

        SqlCapture.statements.clear();
        assertThat(leads.projectFirst(onlyFirst, LeadName.class)).contains(new LeadName("First"));
        String selection = SqlCapture.statements.getFirst().toLowerCase().split(" from ")[0];
        assertThat(selection).contains("name").doesNotContain("stage", "conversation_id", "version", "notes");
        assertThat(SqlCapture.statements).noneMatch(sql -> sql.toLowerCase().contains("lead_notes"));

        assertThat(leads.projectFirst(QuerySpecification.byId(LeadId.newId()), LeadName.class)).isEmpty();
        assertThat(leads.projectSingle(onlyFirst, LeadName.class)).contains(new LeadName("First"));
        assertThatThrownBy(() -> leads.projectSingle(all, LeadName.class))
                .isInstanceOf(IncorrectResultSizeDataAccessException.class);
        assertThat(leads.projectList(all, LeadName.class))
                .containsExactlyInAnyOrder(new LeadName("First"), new LeadName("Second"));
        var page = leads.projectPage(all, LeadName.class, new PageRequest(0, 1));
        assertThat(page.total()).isEqualTo(2);
        assertThat(page.items()).hasSize(1);
        assertThat(leads.projectPage(all, LeadName.class, new PageRequest(2, 1)).items()).isEmpty();
        assertThatThrownBy(() -> leads.projectList(all.include("notes"), LeadName.class))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("includes");
        assertThatThrownBy(() -> leads.projectList(all, InvalidProjection.class))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> leads.projectList(all, LeadEntity.class))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void idListSpecificationsComposeAndFetchAllowedAssociations() {
        Lead first = commands.create("First", null, null).get();
        commands.update(first.getId().toString(), "First", "qualified", List.of("One", "Two"), null);
        Lead second = commands.create("Second", null, null).get();
        commands.create("Excluded", null, null);

        var ids = QuerySpecification.<Lead, LeadId>byIds(List.of(first.getId(), second.getId(), LeadId.newId()))
                .include("notes");
        assertThat(leads.findAll(ids)).satisfiesExactlyInAnyOrder(
                lead -> {
                    assertThat(lead.getId()).isEqualTo(first.getId());
                    assertThat(lead.getNotes()).containsExactly("One", "Two");
                },
                lead -> {
                    assertThat(lead.getId()).isEqualTo(second.getId());
                    assertThat(lead.getNotes()).isEmpty();
                });
        assertThat(leads.findAll(ids.and(QuerySpecification.equal("stage", "qualified"))))
                .extracting(Lead::getId).containsExactly(first.getId());
        assertThat(leads.count(ids)).isEqualTo(2);
        assertThat(leads.exists(ids)).isTrue();
        assertThat(leads.exists(QuerySpecification.<Lead, LeadId>byIds(List.of()))).isFalse();
        assertThat(leads.count()).isEqualTo(3);
        assertThat(leads.exists()).isTrue();

        var firstPage = leads.findPage(ids, new PageRequest(0, 1));
        var secondPage = leads.findPage(ids, new PageRequest(1, 1));
        List<LeadId> sortedIds = List.of(first.getId(), second.getId()).stream()
                .sorted(Comparator.comparing(LeadId::toString)).toList();
        assertThat(firstPage.total()).isEqualTo(2);
        assertThat(firstPage.items()).extracting(Lead::getId).containsExactly(sortedIds.get(0));
        assertThat(secondPage.items()).extracting(Lead::getId).containsExactly(sortedIds.get(1));
        assertThatThrownBy(() -> new PageRequest(-1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThat(leads.findAll(QuerySpecification.<Lead, LeadId>byIds(List.of()))).isEmpty();
        assertThatThrownBy(() -> leads.findAll(ids.include("unknown")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown");
    }

    @Test
    void genericRepositoryParticipatesInTheCallerTransaction() {
        Lead lead = new Lead("Rolled back", null);
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            leads.add(lead);
            leads.flush();
            status.setRollbackOnly();
        });

        assertThat(leads.findById(lead.getId())).isEmpty();
        assertThatThrownBy(leads::flush).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void genericWriteOperationsRemainAtomic() {
        Lead first = new Lead("First", null);
        Lead second = new Lead("Second", null);
        leads.addAll(List.of(first, second));

        first.update("Updated", null, null);
        leads.updateAll(List.of(first));
        first.update("Must roll back", null, null);
        Lead missing = new Lead("Missing", null);
        assertThatThrownBy(() -> leads.updateAll(List.of(first, missing)))
                .isInstanceOf(EntityNotFoundException.class);
        assertThat(leads.findById(first.getId())).get()
                .extracting(Lead::getName).isEqualTo("Updated");

        Lead duplicate = Lead.restore(missing.getId(), "Duplicate", "new", null, List.of());
        assertThatThrownBy(() -> leads.addAll(List.of(missing, duplicate))).isInstanceOf(RuntimeException.class);
        assertThat(leads.findById(missing.getId())).isEmpty();

        first.update("Upserted", null, null);
        leads.upsertAll(List.of(first, missing));
        assertThat(leads.findById(first.getId())).get()
                .extracting(Lead::getName).isEqualTo("Upserted");
        assertThat(leads.findById(missing.getId())).isPresent();

        leads.deleteAll(QuerySpecification.<Lead, LeadId>byIds(List.of(first.getId(), missing.getId())));
        leads.deleteAll(List.of(second));
        assertThat(leads.count()).isZero();
    }

    @Test
    void nativeJpaSpecificationMatchesGenericLeadSearch() {
        Lead percent = commands.create("A% literal", null, null).get();
        commands.changeStage(percent.getId().toString(), "qualified", null);
        commands.create("A_ literal", null, null);
        commands.create("A\\ literal", null, null);
        Lead other = commands.create("A different", null, null).get();
        commands.changeStage(other.getId().toString(), "qualified", null);

        Specification<LeadEntity> nameContainsLiteralPercent = (root, query, builder) ->
                builder.like(builder.lower(root.get("name")), "%\\%%", '\\');
        Specification<LeadEntity> nameContainsLiteralUnderscore = (root, query, builder) ->
                builder.like(builder.lower(root.get("name")), "%\\_%", '\\');
        Specification<LeadEntity> nameContainsLiteralBackslash = (root, query, builder) ->
                builder.like(builder.lower(root.get("name")), "%\\\\%", '\\');
        Specification<LeadEntity> nameContainsLiteral = (root, query, builder) ->
                builder.like(builder.lower(root.get("name")), "%literal%", '\\');
        Specification<LeadEntity> qualified = (root, query, builder) ->
                builder.equal(root.get("stage"), "qualified");

        assertSameSearch("LITERAL", null, nameContainsLiteral, "A% literal", "A_ literal", "A\\ literal");
        assertSameSearch(null, "qualified", qualified, "A% literal", "A different");
        assertSameSearch("%", "qualified", nameContainsLiteralPercent.and(qualified), "A% literal");
        assertSameSearch("%", null, nameContainsLiteralPercent, "A% literal");
        assertSameSearch("_", null, nameContainsLiteralUnderscore, "A_ literal");
        assertSameSearch("\\", null, nameContainsLiteralBackslash, "A\\ literal");
        assertSameSearch("_", "qualified", nameContainsLiteralUnderscore.and(qualified));
    }

    private void assertSameSearch(String name, String stage, Specification<LeadEntity> specification,
                                  String... expectedNames) {
        assertThat(persistedLeads.findAll(specification))
                .extracting(LeadEntity::getName).containsExactlyInAnyOrder(expectedNames);
        assertThat(commands.list(name, stage).get())
                .extracting(Lead::getName).containsExactlyInAnyOrder(expectedNames);
    }

    @Test
    void genericRepositorySavesLoadsAndDeletesLead() {
        Lead created = commands.create("Generic repository", null, null).get();
        commands.update(created.getId().toString(), "Updated", "qualified", java.util.List.of("Note"), null);

        assertThat(leads.findById(created.getId())).get().satisfies(lead -> {
            assertThat(lead.getName()).isEqualTo("Updated");
            assertThat(lead.getStage()).isEqualTo("qualified");
            assertThat(lead.getNotes()).containsExactly("Note");
        });
        assertThat(leads.findAll()).extracting(Lead::getId).contains(created.getId());

        commands.delete(created.getId().toString(), null);
        assertThat(leads.findById(created.getId())).isEmpty();
    }

    @Test
    void invalidLeadIdReturns422AndValidMissingLeadReturns404() throws Exception {
        mvc.perform(get("/leads/missing"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errors[0].field").value("id"))
                .andExpect(jsonPath("$.errors[0].code").value("RequiredUuid"));
        mvc.perform(get("/leads/{id}", java.util.UUID.randomUUID().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("lead.not_found"))
                .andExpect(jsonPath("$.detail").value("Lead not found"));
    }

    @Test
    void mapsTypedSuccessAndFilteredListWithStageAndNotes() throws Exception {
        Lead lead = commands.create("Mapping test", "mapping-flow", null).get();
        commands.update(lead.getId().toString(), "Mapping test", "qualified",
                java.util.List.of("First note", "Second note"), "mapping-flow");

        mvc.perform(get("/leads/{id}", lead.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(lead.getId().toString()))
                .andExpect(jsonPath("$.name").value("Mapping test"))
                .andExpect(jsonPath("$.stage").value("qualified"))
                .andExpect(jsonPath("$.notes[0]").value("First note"))
                .andExpect(jsonPath("$.notes[1]").value("Second note"));
        mvc.perform(get("/leads").param("stage", "qualified"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(lead.getId().toString()))
                .andExpect(jsonPath("$[0].notes.length()").value(2));
    }

    private class LeadPipelineClient {
        Either<List<AppError>, Lead> create(String name, String correlationId, String conversationId) {
            return pipeline.send(new CreateLeadCommand(name, correlationId, conversationId));
        }

        Either<List<AppError>, Lead> changeStage(String id, String stage, String correlationId) {
            return pipeline.send(new ChangeLeadStageCommand(id, stage, correlationId));
        }

        Either<List<AppError>, Lead> update(
                String id, String name, String stage, List<String> notes, String correlationId) {
            return pipeline.send(new UpdateLeadCommand(id, name, stage, notes, correlationId));
        }

        Either<List<AppError>, Lead> get(String id) {
            return pipeline.send(new GetLeadQuery(id));
        }

        Either<List<AppError>, List<Lead>> list(String name, String stage) {
            return pipeline.send(new ListLeadsQuery(name, stage));
        }

        Either<List<AppError>, Void> delete(String id, String correlationId) {
            return pipeline.send(new DeleteLeadCommand(id, correlationId));
        }
    }
}
