package com.ringflow.project.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface ProjectCatalogQuery {

    List<BuildSummary> listBuilds(TenantId tenantId, ActorId actorId, ProjectId projectId);

    record BuildSummary(UUID id, String code, String name, LocalDate targetDate) {}
}
