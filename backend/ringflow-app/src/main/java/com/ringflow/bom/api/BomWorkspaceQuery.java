package com.ringflow.bom.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BomWorkspaceQuery {

    Optional<Workspace> find(
            TenantId tenantId, ActorId actorId, ProjectId projectId, UUID buildId, UUID requestedBomVersionId);

    record Workspace(
            Project project,
            Build build,
            BomVersion bomVersion,
            List<Occurrence> occurrences,
            Actions actions) {
        public Workspace {
            occurrences = List.copyOf(occurrences);
        }
    }

    record Project(UUID id, String name, String timezone) {}

    record Build(UUID id, String code, String name, java.time.LocalDate targetDate) {}

    record BomVersion(UUID id, int versionNumber, String state, long rowVersion) {}

    record Occurrence(
            UUID id,
            UUID parentId,
            String path,
            int depth,
            String partRef,
            String displayName,
            BigDecimal quantity,
            String unit,
            String readiness,
            long rowVersion,
            boolean hasChildren) {}

    record Actions(boolean canEdit, boolean canPublish) {}
}
