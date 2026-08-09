package com.ringflow.sharedkernel;

import java.time.LocalDate;
import java.util.Objects;

public record BusinessDate(LocalDate value) {
    public BusinessDate {
        Objects.requireNonNull(value, "value");
    }
}

