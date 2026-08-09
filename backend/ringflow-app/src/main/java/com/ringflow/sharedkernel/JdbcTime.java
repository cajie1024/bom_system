package com.ringflow.sharedkernel;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** PostgreSQL JDBC supports {@link OffsetDateTime} for {@code timestamptz}, not {@link Instant}. */
public final class JdbcTime {

    private JdbcTime() {}

    public static OffsetDateTime utc(Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
