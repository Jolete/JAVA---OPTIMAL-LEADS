package com.optimalleads.core.persistence;

import com.optimalleads.core.application.port.AggregateRepository;
import com.optimalleads.core.application.query.PageRequest;
import com.optimalleads.core.application.query.PageResult;
import com.optimalleads.core.application.query.QuerySpecification;
import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.metamodel.Attribute;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.support.JpaEntityInformationSupport;
import org.springframework.data.jpa.repository.support.JpaRepositoryImplementation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Transactional(readOnly = true)
public class JpaAggregateRepositoryAdapter<A extends AggregateRoot<ID>, ID extends AggregateRootId<?>, E, K>
        implements AggregateRepository<A, ID> {
    private final JpaRepositoryImplementation<E, K> entities;
    private final AggregatePersistenceMapper<A, ID, E, K> mapper;
    private final EntityManager entityManager;
    private final Class<E> entityType;

    public JpaAggregateRepositoryAdapter(JpaRepositoryImplementation<E, K> entities,
                                         AggregatePersistenceMapper<A, ID, E, K> mapper,
                                         EntityManager entityManager, Class<E> entityType) {
        this.entities = entities;
        this.mapper = mapper;
        this.entityManager = entityManager;
        this.entityType = entityType;
    }

    @Override
    public Optional<A> findById(ID id) {
        return entities.findById(mapper.toPersistenceId(id)).map(mapper::toDomain);
    }

    @Override
    @Transactional
    public A save(A aggregate) {
        E entity = entities.findById(mapper.toPersistenceId(aggregate.getId())).orElse(null);
        if (entity == null) {
            entity = mapper.toEntity(aggregate);
        } else {
            mapper.updateEntity(aggregate, entity);
        }
        return mapper.toDomain(entities.save(entity));
    }

    @Override
    @Transactional
    public A add(A aggregate) {
        E entity = mapper.toEntity(aggregate);
        entityManager.persist(entity);
        return mapper.toDomain(entity);
    }

    @Override
    @Transactional
    public List<A> addAll(Iterable<A> aggregates) {
        return mapAggregates(aggregates, this::add);
    }

    @Override
    @Transactional
    public A update(A aggregate) {
        E entity = entities.findById(mapper.toPersistenceId(aggregate.getId()))
                .orElseThrow(() -> new EntityNotFoundException("Aggregate not found: " + aggregate.getId()));
        mapper.updateEntity(aggregate, entity);
        return mapper.toDomain(entities.save(entity));
    }

    @Override
    @Transactional
    public List<A> updateAll(Iterable<A> aggregates) {
        return mapAggregates(aggregates, this::update);
    }

    @Override
    @Transactional
    public A upsert(A aggregate) {
        return save(aggregate);
    }

    @Override
    @Transactional
    public List<A> upsertAll(Iterable<A> aggregates) {
        return mapAggregates(aggregates, this::upsert);
    }

    private List<A> mapAggregates(Iterable<A> aggregates, Function<A, A> operation) {
        List<A> result = new ArrayList<>();
        aggregates.forEach(aggregate -> result.add(operation.apply(aggregate)));
        return List.copyOf(result);
    }

    @Override
    public List<A> findAll() {
        return entities.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<A> findAll(QuerySpecification<A> specification) {
        return entities.findAll(translate(specification))
                .stream().map(mapper::toDomain).toList();
    }

    @Override
    public PageResult<A> findPage(QuerySpecification<A> specification, PageRequest page) {
        String idField = idAttributeName();
        var pageable = pageable(page, idField);
        var results = entities.findAll(translateCriteria(specification), pageable);
        if (!specification.includes().isEmpty() && results.hasContent()) {
            var information = JpaEntityInformationSupport.getEntityInformation(entityType, entityManager);
            List<?> ids = results.getContent().stream().map(information::getId).toList();
            Specification<E> pageIds = (root, query, builder) -> root.get(idField).in(ids);
            entities.findAll(translate(specification).and(pageIds));
        }
        return new PageResult<>(results.getContent().stream().map(mapper::toDomain).toList(),
                results.getTotalElements(), page.page(), page.size());
    }

    @Override
    public Optional<A> firstOrDefault(QuerySpecification<A> specification) {
        return entities.findBy(translate(specification), query -> query.first()).map(mapper::toDomain);
    }

    @Override
    public Optional<A> singleOrDefault(QuerySpecification<A> specification) {
        return entities.findOne(translate(specification)).map(mapper::toDomain);
    }

    @Override
    public <P> Optional<P> projectFirst(QuerySpecification<A> specification, Class<P> projection) {
        return entities.findBy(projectionCriteria(specification, projection),
                query -> query.as(projection).first());
    }

    @Override
    public <P> Optional<P> projectSingle(QuerySpecification<A> specification, Class<P> projection) {
        return entities.findBy(projectionCriteria(specification, projection),
                query -> query.as(projection).one());
    }

    @Override
    public <P> List<P> projectList(QuerySpecification<A> specification, Class<P> projection) {
        return entities.findBy(projectionCriteria(specification, projection),
                query -> query.as(projection).all());
    }

    @Override
    public <P> PageResult<P> projectPage(QuerySpecification<A> specification, Class<P> projection,
                                          PageRequest page) {
        var pageable = org.springframework.data.domain.PageRequest.of(page.page(), page.size(),
                pageableSort(page, idAttributeName()));
        var result = entities.findBy(projectionCriteria(specification, projection),
                query -> query.as(projection).page(pageable));
        return new PageResult<>(result.getContent(), result.getTotalElements(), page.page(), page.size());
    }

    private <P> Specification<E> projectionCriteria(QuerySpecification<A> specification, Class<P> projection) {
        if (!specification.includes().isEmpty()) {
            throw new IllegalArgumentException("Projection queries do not support includes");
        }
        if (projection == null || !projection.isRecord() || projection.getRecordComponents().length == 0) {
            throw new IllegalArgumentException("Projection must be a non-empty record of basic entity attributes");
        }
        var entity = entityManager.getMetamodel().entity(entityType);
        for (var component : projection.getRecordComponents()) {
            Attribute<?, ?> attribute = entity.getAttribute(component.getName());
            if (attribute.getPersistentAttributeType() != Attribute.PersistentAttributeType.BASIC) {
                throw new IllegalArgumentException("Projection attribute must be basic: " + component.getName());
            }
        }
        return translateCriteria(specification);
    }

    @Override
    public long count() {
        return entities.count();
    }

    @Override
    public long count(QuerySpecification<A> specification) {
        return entities.count(translateCriteria(specification));
    }

    @Override
    public boolean exists() {
        return entities.exists((root, query, builder) -> builder.conjunction());
    }

    @Override
    public boolean exists(QuerySpecification<A> specification) {
        return entities.exists(translateCriteria(specification));
    }

    private Specification<E> translate(QuerySpecification<A> specification) {
        return JpaQuerySpecifications.translate(specification, mapper, this::idAttributeName);
    }

    private Specification<E> translateCriteria(QuerySpecification<A> specification) {
        return JpaQuerySpecifications.translate(specification, mapper, this::idAttributeName, false);
    }

    private String idAttributeName() {
        var id = JpaEntityInformationSupport.getEntityInformation(entityType, entityManager).getIdAttribute();
        if (id == null) {
            throw new IllegalArgumentException("Specifications require a single JPA identifier attribute for "
                    + entityType.getName());
        }
        return id.getName();
    }

    private org.springframework.data.domain.PageRequest pageable(PageRequest page, String idField) {
        return org.springframework.data.domain.PageRequest.of(page.page(), page.size(), pageableSort(page, idField));
    }

    private Sort pageableSort(PageRequest page, String idField) {
        String field = "id".equals(page.sortBy()) ? idField : mapper.queryFields().get(page.sortBy());
        if (field == null) {
            throw new IllegalArgumentException("Unsupported sort field: " + page.sortBy());
        }
        Sort.Direction direction = page.direction() == PageRequest.Direction.ASC
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(direction, field);
        return field.equals(idField) ? sort : sort.and(Sort.by(direction, idField));
    }

    @Override
    @Transactional
    public void delete(A aggregate) {
        entities.deleteById(mapper.toPersistenceId(aggregate.getId()));
    }

    @Override
    @Transactional
    public void deleteAll(Iterable<A> aggregates) {
        aggregates.forEach(this::delete);
    }

    @Override
    @Transactional
    public void deleteAll(QuerySpecification<A> specification) {
        entities.deleteAll(entities.findAll(translate(specification)));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void flush() {
        entities.flush();
    }
}
