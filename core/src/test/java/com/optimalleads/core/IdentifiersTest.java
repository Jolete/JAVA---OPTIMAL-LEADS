package com.optimalleads.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.optimalleads.core.domain.Identifiers;
import org.junit.jupiter.api.Test;

class IdentifiersTest {
    @Test
    void uuidValidationReturnsFalseForInvalidValues() {
        assertThat(Identifiers.isValidUuid("550e8400-e29b-41d4-a716-446655440000")).isTrue();
        assertThat(Identifiers.isValidUuid("550E8400-E29B-41D4-A716-446655440000")).isTrue();
        assertThat(Identifiers.isValidUuid(null)).isFalse();
        assertThat(Identifiers.isValidUuid("")).isFalse();
        assertThat(Identifiers.isValidUuid("not-a-uuid")).isFalse();
        assertThat(Identifiers.isValidUuid("1-1-1-1-1")).isFalse();
        assertThat(Identifiers.isValidUuid("00000000-0000-0000-0000-000000000000")).isFalse();
        assertThat(Identifiers.isValidUuid("550e8400-e29b-41d4-a716-44665544000g")).isFalse();
    }

    @Test
    void textIdentifiersMustNotBeNullOrBlankAndKeepTheirContent() {
        assertThat(Identifiers.requireNonBlank(" id ")).isEqualTo(" id ");
        assertThatThrownBy(() -> Identifiers.requireNonBlank(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Identifiers.requireNonBlank("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Identifiers.requireNonBlank(" \t")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void positiveIntegerIdentifiersRejectNullZeroAndNegatives() {
        assertThat(Identifiers.requirePositive(1)).isEqualTo(1);
        assertThatThrownBy(() -> Identifiers.requirePositive((Integer) null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Identifiers.requirePositive(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Identifiers.requirePositive(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void positiveLongIdentifiersRejectNullZeroAndNegatives() {
        assertThat(Identifiers.requirePositive(Long.MAX_VALUE)).isEqualTo(Long.MAX_VALUE);
        assertThatThrownBy(() -> Identifiers.requirePositive((Long) null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Identifiers.requirePositive(0L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Identifiers.requirePositive(-1L)).isInstanceOf(IllegalArgumentException.class);
    }
}
