package com.ringflow.project.internal;

import java.time.LocalDate;

final class WorkingDayCalculator {

    LocalDate shift(BusinessCalendar calendar, LocalDate start, int workingDays) {
        if (workingDays == 0) return start;
        int direction = workingDays > 0 ? 1 : -1;
        int remaining = Math.abs(workingDays);
        var cursor = start;
        while (remaining > 0) {
            cursor = cursor.plusDays(direction);
            if (calendar.isWorkingDay(cursor)) remaining--;
        }
        return cursor;
    }
}
