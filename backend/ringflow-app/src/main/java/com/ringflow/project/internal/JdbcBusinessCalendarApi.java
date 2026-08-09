package com.ringflow.project.internal;

import com.ringflow.project.api.BusinessCalendarApi;
import com.ringflow.sharedkernel.BusinessDate;
import com.ringflow.sharedkernel.TenantId;
import com.ringflow.sharedkernel.Version;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!static-smoke")
class JdbcBusinessCalendarApi implements BusinessCalendarApi {

    private final JdbcClient jdbcClient;
    private final WorkingDayCalculator calculator = new WorkingDayCalculator();

    JdbcBusinessCalendarApi(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    @Transactional(readOnly = true)
    public ShiftResult shiftWorkingDays(TenantId tenantId, UUID calendarId, BusinessDate start, int workingDays) {
        var header = jdbcClient.sql("""
                        SELECT zone_id, calendar_version
                        FROM ringflow.business_calendar
                        WHERE tenant_id = :tenantId AND id = :calendarId
                        """)
                .param("tenantId", tenantId.value())
                .param("calendarId", calendarId)
                .query((row, ignored) -> new CalendarHeader(
                        ZoneId.of(row.getString("zone_id")), new Version(row.getLong("calendar_version"))))
                .optional()
                .orElseThrow(() -> new IllegalArgumentException("Business calendar not found"));

        Map<LocalDate, BusinessCalendar.DayType> exceptions = jdbcClient.sql("""
                        SELECT business_date, day_type
                        FROM ringflow.business_calendar_day
                        WHERE calendar_id = :calendarId
                        """)
                .param("calendarId", calendarId)
                .query((row, ignored) -> Map.entry(
                        row.getObject("business_date", LocalDate.class),
                        BusinessCalendar.DayType.valueOf(row.getString("day_type"))))
                .list()
                .stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
        var calendar = new BusinessCalendar(calendarId, header.zoneId(), header.version(), exceptions);
        return new ShiftResult(new BusinessDate(calculator.shift(calendar, start.value(), workingDays)), header.version());
    }

    private record CalendarHeader(ZoneId zoneId, Version version) {}
}
