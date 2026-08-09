package com.ringflow.sharedkernel;

import java.math.BigDecimal;
import java.util.Objects;

public record Quantity(BigDecimal value, String unit) {
    public Quantity {
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(unit, "unit");
        if (value.signum() < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
        if (unit.isBlank()) {
            throw new IllegalArgumentException("unit must not be blank");
        }
    }
}

