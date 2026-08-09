package com.ringflow.project.api;

import com.ringflow.sharedkernel.BusinessDate;
import com.ringflow.sharedkernel.TenantId;
import com.ringflow.sharedkernel.Version;
import java.util.UUID;

public interface BusinessCalendarApi {

    ShiftResult shiftWorkingDays(TenantId tenantId, UUID calendarId, BusinessDate start, int workingDays);

    record ShiftResult(BusinessDate date, Version calendarVersion) {}
}
