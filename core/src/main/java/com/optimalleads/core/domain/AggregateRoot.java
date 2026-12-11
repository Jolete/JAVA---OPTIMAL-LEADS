package com.optimalleads.core.domain;

public abstract class AggregateRoot<ID extends AggregateRootId<?>> extends Entity<ID> {
    protected AggregateRoot(ID id) {
        super(id);
    }
}
