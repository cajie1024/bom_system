package com.ringflow.project.internal;

import com.ringflow.sharedkernel.Version;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;

record BusinessCalendar(UUID id, ZoneId zoneId, Version version, Map<LocalDate, DayType> exceptions) {

    BusinessCalendar {
        exceptions = Map.copyOf(exceptions);
    }

    boolean isWorkingDay(LocalDate date) {
        var exception = exceptions.get(date);
        if (exception != null) return exception == DayType.MAKEUP_WORKDAY;
        return date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY;
    }

    enum DayType {
        HOLIDAY,
        MAKEUP_WORKDAY
    }
}
