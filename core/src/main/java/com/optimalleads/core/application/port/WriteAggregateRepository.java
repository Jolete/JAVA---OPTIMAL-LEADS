package com.optimalleads.core.application.port;

import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import com.optimalleads.core.application.query.QuerySpecification;
import java.util.List;

public interface WriteAggregateRepository<A extends AggregateRoot<ID>, ID extends AggregateRootId<?>> {
    A save(A aggregate);

    A add(A aggregate);

    List<A> addAll(Iterable<A> aggregates);

    A update(A aggregate);

    List<A> updateAll(Iterable<A> aggregates);

    A upsert(A aggregate);

    List<A> upsertAll(Iterable<A> aggregates);

    void delete(A aggregate);

    void deleteAll(Iterable<A> aggregates);

    void deleteAll(QuerySpecification<A> specification);

    void flush();
}
