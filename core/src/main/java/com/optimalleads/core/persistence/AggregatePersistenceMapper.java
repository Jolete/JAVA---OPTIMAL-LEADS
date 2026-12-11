package com.optimalleads.core.persistence;

import java.util.Map;

public interface AggregatePersistenceMapper<A, ID, E, K> {
    Class<ID> domainIdType();

    K toPersistenceId(ID id);

    A toDomain(E entity);

    E toEntity(A aggregate);

    void updateEntity(A aggregate, E entity);

    default Map<String, String> queryFields() {
        return Map.of();
    }

    default Map<String, String> queryAssociations() {
        return Map.of();
    }
}
