package com.ringflow.project.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.util.Optional;
import java.util.UUID;

public interface ProjectContextQuery {

    Optional<ProjectContext> find(TenantId tenantId, ActorId actorId, ProjectId projectId, UUID buildId);
}
