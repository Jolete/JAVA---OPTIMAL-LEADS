package com.optimalleads.core.application.port;

import com.optimalleads.core.application.query.QuerySpecification;
import com.optimalleads.core.application.query.PageRequest;
import com.optimalleads.core.application.query.PageResult;
import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import java.util.List;
import java.util.Optional;

public interface QueryableAggregateRepository<A extends AggregateRoot<ID>, ID extends AggregateRootId<?>> {
    Optional<A> findById(ID id);

    List<A> findAll();

    List<A> findAll(QuerySpecification<A> specification);

    PageResult<A> findPage(QuerySpecification<A> specification, PageRequest page);

    Optional<A> firstOrDefault(QuerySpecification<A> specification);

    Optional<A> singleOrDefault(QuerySpecification<A> specification);

    <P> Optional<P> projectFirst(QuerySpecification<A> specification, Class<P> projection);

    <P> Optional<P> projectSingle(QuerySpecification<A> specification, Class<P> projection);

    <P> List<P> projectList(QuerySpecification<A> specification, Class<P> projection);

    <P> PageResult<P> projectPage(QuerySpecification<A> specification, Class<P> projection, PageRequest page);

    long count();

    long count(QuerySpecification<A> specification);

    boolean exists();

    boolean exists(QuerySpecification<A> specification);
}
