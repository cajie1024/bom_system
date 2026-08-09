package com.ringflow.planning;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlanningEngineTest {

    private final PlanningEngine engine = new PlanningEngine();

    @Test
    void produces_stable_output_for_the_same_explicit_input() {
        var input = new PlanningEngine.PlanningInput(
                "fixture-v1",
                LocalDate.of(2026, 8, 8),
                List.of(
                        new PlanningEngine.PlanningItem("occ-b", LocalDate.of(2026, 9, 2)),
                        new PlanningEngine.PlanningItem("occ-a", LocalDate.of(2026, 9, 1))));

        var first = engine.calculate(input);
        var second = engine.calculate(input);

        assertThat(first).isEqualTo(second);
        assertThat(first.orderedItems())
                .extracting(PlanningEngine.PlanningItem::stableId)
                .containsExactly("occ-a", "occ-b");
    }
}

