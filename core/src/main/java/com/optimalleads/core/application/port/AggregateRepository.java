package com.optimalleads.core.application.port;

import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;

public interface AggregateRepository<A extends AggregateRoot<ID>, ID extends AggregateRootId<?>>
        extends QueryableAggregateRepository<A, ID>, WriteAggregateRepository<A, ID> {
}
