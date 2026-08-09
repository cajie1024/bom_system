package com.ringflow.bom.api;

import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import com.ringflow.sharedkernel.Version;
import java.util.UUID;

public interface BomCommandService {

    DraftResult createDraft(CreateBomDraftCommand command);

    AddOccurrenceResult addOccurrence(AddOccurrenceCommand command);

    MutationResult updateOccurrence(UpdateOccurrenceCommand command);

    MutationResult removeOccurrence(RemoveOccurrenceCommand command);

    ValidationResult validate(TenantId tenantId, ActorId actorId, ProjectId projectId, UUID buildId, UUID bomVersionId);

    PublishResult publish(PublishBomCommand command);

    record DraftResult(UUID bomVersionId, int versionNumber, Version rowVersion) {}

    record AddOccurrenceResult(UUID occurrenceId, Version bomRowVersion, String readiness) {}

    record MutationResult(UUID occurrenceId, Version occurrenceRowVersion, Version bomRowVersion) {}

    record ValidationResult(boolean valid, int activeOccurrenceCount, java.util.List<String> issues) {
        public ValidationResult {
            issues = java.util.List.copyOf(issues);
        }
    }

    record PublishResult(UUID bomVersionId, int versionNumber, Version rowVersion, String state) {}
}
