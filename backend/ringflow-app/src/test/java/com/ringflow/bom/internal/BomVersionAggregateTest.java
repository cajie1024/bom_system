package com.ringflow.bom.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ringflow.bom.api.BomConflictException;
import com.ringflow.sharedkernel.Version;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BomVersionAggregateTest {

    @Test
    void keeps_same_part_as_distinct_occurrences_under_different_parents() {
        var aggregate = new BomVersionAggregate(UUID.randomUUID(), BomVersionAggregate.State.DRAFT, new Version(1));
        var parentA = aggregate.add(UUID.randomUUID(), null, "ASSEMBLY-A", new Version(1));
        var parentB = aggregate.add(UUID.randomUUID(), null, "ASSEMBLY-B", new Version(2));
        var occurrenceA = aggregate.add(UUID.randomUUID(), parentA.id(), "PART-001", new Version(3));
        var occurrenceB = aggregate.add(UUID.randomUUID(), parentB.id(), "PART-001", new Version(4));

        assertThat(occurrenceA.id()).isNotEqualTo(occurrenceB.id());
        assertThat(occurrenceA.path()).isNotEqualTo(occurrenceB.path());
        assertThat(aggregate.rowVersion()).isEqualTo(new Version(5));
    }

    @Test
    void published_version_is_immutable() {
        var aggregate = new BomVersionAggregate(UUID.randomUUID(), BomVersionAggregate.State.PUBLISHED, new Version(3));
        assertThatThrownBy(() -> aggregate.add(UUID.randomUUID(), null, "PART-001", new Version(3)))
                .isInstanceOf(BomConflictException.class)
                .extracting("code")
                .isEqualTo("BOM_PUBLISHED_IMMUTABLE");
    }

    @Test
    void stale_base_version_does_not_overwrite() {
        var aggregate = new BomVersionAggregate(UUID.randomUUID(), BomVersionAggregate.State.DRAFT, new Version(4));
        assertThatThrownBy(() -> aggregate.add(UUID.randomUUID(), null, "PART-001", new Version(3)))
                .isInstanceOf(BomConflictException.class)
                .extracting("code")
                .isEqualTo("BOM_VERSION_CONFLICT");
    }
}
