package com.ringflow.project.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.ringflow.sharedkernel.Version;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkingDayCalculatorTest {

    private final WorkingDayCalculator calculator = new WorkingDayCalculator();

    @Test
    void honors_holidays_and_makeup_workdays() {
        var calendar = new BusinessCalendar(
                UUID.randomUUID(),
                ZoneId.of("Asia/Shanghai"),
                new Version(3),
                Map.of(
                        LocalDate.of(2026, 10, 1), BusinessCalendar.DayType.HOLIDAY,
                        LocalDate.of(2026, 10, 3), BusinessCalendar.DayType.MAKEUP_WORKDAY));

        assertThat(calculator.shift(calendar, LocalDate.of(2026, 9, 30), 2))
                .isEqualTo(LocalDate.of(2026, 10, 3));
    }

    @Test
    void different_calendars_produce_explainable_results() {
        var start = LocalDate.of(2026, 8, 7);
        var normal = new BusinessCalendar(UUID.randomUUID(), ZoneId.of("Asia/Shanghai"), new Version(1), Map.of());
        var supplier = new BusinessCalendar(
                UUID.randomUUID(),
                ZoneId.of("Asia/Shanghai"),
                new Version(7),
                Map.of(LocalDate.of(2026, 8, 10), BusinessCalendar.DayType.HOLIDAY));

        assertThat(calculator.shift(normal, start, 1)).isEqualTo(LocalDate.of(2026, 8, 10));
        assertThat(calculator.shift(supplier, start, 1)).isEqualTo(LocalDate.of(2026, 8, 11));
    }
}
