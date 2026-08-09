package com.ringflow.project.api;

import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import com.ringflow.sharedkernel.Version;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

public record ProjectContext(
        TenantId tenantId,
        ProjectId projectId,
        String projectName,
        UUID buildId,
        String buildName,
        LocalDate targetDate,
        UUID calendarId,
        Version calendarVersion,
        ZoneId zoneId) {}
