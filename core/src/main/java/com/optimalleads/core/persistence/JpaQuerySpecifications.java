package com.optimalleads.core.persistence;

import com.optimalleads.core.application.query.QuerySpecification;
import com.optimalleads.core.domain.AggregateRootId;
import jakarta.persistence.criteria.JoinType;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.data.jpa.domain.Specification;

public final class JpaQuerySpecifications {
    private JpaQuerySpecifications() {}

    public static <A, ID extends AggregateRootId<?>, E, K> Specification<E> translate(
            QuerySpecification<A> specification, AggregatePersistenceMapper<A, ID, E, K> mapper,
            Supplier<String> idAttributeName) {
        return translate(specification, mapper, idAttributeName, true);
    }

    public static <A, ID extends AggregateRootId<?>, E, K> Specification<E> translate(
            QuerySpecification<A> specification, AggregatePersistenceMapper<A, ID, E, K> mapper,
            Supplier<String> idAttributeName, boolean fetchAssociations) {
        Function<AggregateRootId<?>, K> toPersistenceId =
                id -> mapper.toPersistenceId(mapper.domainIdType().cast(id));
        Specification<E> predicate = translateExpression(
                specification.expression(), mapper.queryFields(), toPersistenceId, idAttributeName);
        List<String> associations = specification.includes().stream().map(name -> {
            String association = mapper.queryAssociations().get(name);
            if (association == null) {
                throw new IllegalArgumentException("Unsupported query association: " + name);
            }
            return association;
        }).toList();
        if (associations.isEmpty() || !fetchAssociations) {
            return predicate;
        }
        return predicate.and((root, query, builder) -> {
            associations.forEach(association -> root.fetch(association, JoinType.LEFT));
            query.distinct(true);
            return builder.conjunction();
        });
    }

    private static <E, K> Specification<E> translateExpression(
            QuerySpecification.Expression expression, Map<String, String> fields,
            Function<AggregateRootId<?>, K> toPersistenceId, Supplier<String> idAttributeName) {
        if (expression instanceof QuerySpecification.All) {
            return (root, query, builder) -> builder.conjunction();
        }
        if (expression instanceof QuerySpecification.TextComparison comparison) {
            String field = fields.get(comparison.field());
            if (field == null) {
                throw new IllegalArgumentException("Unsupported query field: " + comparison.field());
            }
            return switch (comparison.operator()) {
                case EQUALS -> (root, query, builder) -> builder.equal(root.get(field), comparison.value());
                case CONTAINS_IGNORE_CASE -> {
                    String literal = comparison.value().toLowerCase(Locale.ROOT)
                            .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                    yield (root, query, builder) ->
                            builder.like(builder.lower(root.get(field)), "%" + literal + "%", '\\');
                }
            };
        }
        if (expression instanceof QuerySpecification.IdEquals comparison) {
            String field = idAttributeName.get();
            K id = toPersistenceId.apply(comparison.id());
            return (root, query, builder) -> builder.equal(root.get(field), id);
        }
        if (expression instanceof QuerySpecification.IdIn comparison) {
            String field = idAttributeName.get();
            List<K> ids = comparison.ids().stream().map(toPersistenceId).toList();
            if (ids.isEmpty()) {
                return (root, query, builder) -> builder.disjunction();
            }
            return (root, query, builder) -> root.get(field).in(ids);
        }
        QuerySpecification.Junction junction = (QuerySpecification.Junction) expression;
        Specification<E> left = translateExpression(junction.left(), fields, toPersistenceId, idAttributeName);
        Specification<E> right = translateExpression(junction.right(), fields, toPersistenceId, idAttributeName);
        return switch (junction.operator()) {
            case AND -> left.and(right);
            case OR -> left.or(right);
        };
    }
}
