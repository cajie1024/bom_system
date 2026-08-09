package com.ringflow.planning;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure planning boundary. Runtime adapters must provide every input explicitly.
 */
public final class PlanningEngine {

    public PlanningResult calculate(PlanningInput input) {
        Objects.requireNonNull(input, "input");

        var orderedItems = input.items().stream()
                .sorted(Comparator.comparing(PlanningItem::stableId))
                .toList();

        return new PlanningResult(input.inputVersion(), orderedItems);
    }

    public record PlanningInput(String inputVersion, LocalDate businessDate, List<PlanningItem> items) {
        public PlanningInput {
            Objects.requireNonNull(inputVersion, "inputVersion");
            Objects.requireNonNull(businessDate, "businessDate");
            items = List.copyOf(items);
        }
    }

    public record PlanningItem(String stableId, LocalDate requiredDate) {
        public PlanningItem {
            Objects.requireNonNull(stableId, "stableId");
            Objects.requireNonNull(requiredDate, "requiredDate");
        }
    }

    public record PlanningResult(String inputVersion, List<PlanningItem> orderedItems) {
        public PlanningResult {
            orderedItems = List.copyOf(orderedItems);
        }
    }
}

