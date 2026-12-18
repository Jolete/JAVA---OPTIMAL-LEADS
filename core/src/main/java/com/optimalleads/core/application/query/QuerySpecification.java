package com.optimalleads.core.application.query;

import com.optimalleads.core.domain.AggregateRoot;
import com.optimalleads.core.domain.AggregateRootId;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class QuerySpecification<T> {
    public sealed interface Expression permits All, TextComparison, IdEquals, IdIn, Junction {}

    public record All() implements Expression {}

    public enum Operator { EQUALS, CONTAINS_IGNORE_CASE }
    public enum JunctionOperator { AND, OR }

    public record TextComparison(String field, Operator operator, String value) implements Expression {
        public TextComparison {
            if (field == null || field.isBlank()) {
                throw new IllegalArgumentException("A query field is required");
            }
            Objects.requireNonNull(operator, "operator");
            Objects.requireNonNull(value, "value");
        }
    }

    public record IdEquals(AggregateRootId<?> id) implements Expression {
        public IdEquals {
            Objects.requireNonNull(id, "id");
        }
    }

    public record IdIn(List<AggregateRootId<?>> ids) implements Expression {
        public IdIn {
            ids = List.copyOf(ids);
        }
    }

    public record Junction(Expression left, JunctionOperator operator, Expression right) implements Expression {
        public Junction {
            Objects.requireNonNull(left, "left");
            Objects.requireNonNull(operator, "operator");
            Objects.requireNonNull(right, "right");
        }
    }

    private final Expression expression;
    private final Set<String> includes;

    private QuerySpecification(Expression expression) {
        this(expression, Set.of());
    }

    private QuerySpecification(Expression expression, Set<String> includes) {
        this.expression = expression;
        this.includes = Set.copyOf(includes);
    }

    public static <T> QuerySpecification<T> all() {
        return new QuerySpecification<>(new All());
    }

    public static <T> QuerySpecification<T> equal(String field, String value) {
        return new QuerySpecification<>(new TextComparison(field, Operator.EQUALS, value));
    }

    public static <T> QuerySpecification<T> containsIgnoreCase(String field, String value) {
        return new QuerySpecification<>(new TextComparison(field, Operator.CONTAINS_IGNORE_CASE, value));
    }

    public static <T extends AggregateRoot<ID>, ID extends AggregateRootId<?>> QuerySpecification<T> byId(ID id) {
        return new QuerySpecification<>(new IdEquals(id));
    }

    public static <T extends AggregateRoot<ID>, ID extends AggregateRootId<?>> QuerySpecification<T> byIds(
            Collection<ID> ids) {
        return new QuerySpecification<>(new IdIn(List.copyOf(ids)));
    }

    public QuerySpecification<T> include(String association) {
        if (association == null || association.isBlank()) {
            throw new IllegalArgumentException("A query association is required");
        }
        Set<String> combined = new LinkedHashSet<>(includes);
        combined.add(association);
        return new QuerySpecification<>(expression, combined);
    }

    public QuerySpecification<T> and(QuerySpecification<T> other) {
        return combine(other, JunctionOperator.AND);
    }

    public QuerySpecification<T> or(QuerySpecification<T> other) {
        return combine(other, JunctionOperator.OR);
    }

    private QuerySpecification<T> combine(QuerySpecification<T> other, JunctionOperator operator) {
        Objects.requireNonNull(other, "other");
        Set<String> combined = new LinkedHashSet<>(includes);
        combined.addAll(other.includes);
        return new QuerySpecification<>(new Junction(expression, operator, other.expression), combined);
    }

    public Expression expression() {
        return expression;
    }

    public Set<String> includes() {
        return includes;
    }
}
