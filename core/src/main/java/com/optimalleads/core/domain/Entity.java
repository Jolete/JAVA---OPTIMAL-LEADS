package com.optimalleads.core.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public abstract class Entity<ID> {
    private final ID id;
    private final List<DomainEvent> domainEvents = new ArrayList<>();

    protected Entity(ID id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    public final ID getId() {
        return id;
    }

    public final List<DomainEvent> getDomainEvents() {
        return List.copyOf(domainEvents);
    }

    protected final void raiseDomainEvent(DomainEvent event) {
        domainEvents.add(Objects.requireNonNull(event, "event"));
    }

    public final void clearDomainEvents() {
        domainEvents.clear();
    }

    public final void removeDomainEvent(DomainEvent event) {
        domainEvents.remove(event);
    }

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        Entity<?> entity = (Entity<?>) other;
        return id.equals(entity.id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(getClass(), id);
    }
}
