package com.ringflow.bom.internal;

import com.ringflow.bom.api.AddOccurrenceCommand;
import com.ringflow.bom.api.BomCommandService;
import com.ringflow.bom.api.BomConflictException;
import com.ringflow.bom.api.BomWorkspaceQuery;
import com.ringflow.bom.api.CreateBomDraftCommand;
import com.ringflow.bom.api.PublishBomCommand;
import com.ringflow.bom.api.RemoveOccurrenceCommand;
import com.ringflow.bom.api.UpdateOccurrenceCommand;
import com.ringflow.identity.api.RingFlowPrincipal;
import com.ringflow.sharedkernel.CorrelationId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.Quantity;
import com.ringflow.sharedkernel.Version;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/builds/{buildId}")
@Profile("!static-smoke")
class BomController {

    private final BomWorkspaceQuery workspaceQuery;
    private final BomCommandService commandService;

    BomController(BomWorkspaceQuery workspaceQuery, BomCommandService commandService) {
        this.workspaceQuery = workspaceQuery;
        this.commandService = commandService;
    }

    @GetMapping("/workbench")
    BomWorkspaceQuery.Workspace workspace(
            @AuthenticationPrincipal RingFlowPrincipal principal,
            @PathVariable UUID projectId,
            @PathVariable UUID buildId,
            @RequestParam(required = false) UUID bomVersionId) {
        return workspaceQuery
                .find(principal.tenantId(), principal.actorId(), new ProjectId(projectId), buildId, bomVersionId)
                .orElseThrow(() -> new BomConflictException(
                        "BOM_WORKSPACE_NOT_FOUND", "BOM workspace does not exist"));
    }

    @PostMapping("/bom-drafts")
    @ResponseStatus(HttpStatus.CREATED)
    BomCommandService.DraftResult createDraft(
            @AuthenticationPrincipal RingFlowPrincipal principal,
            @PathVariable UUID projectId,
            @PathVariable UUID buildId,
            @Valid @RequestBody CreateDraftRequest body,
            HttpServletRequest request) {
        return commandService.createDraft(new CreateBomDraftCommand(
                principal.tenantId(), principal.actorId(), new ProjectId(projectId), buildId,
                body.basedOnVersionId(), correlation(request)));
    }

    @PostMapping("/bom-versions/{bomVersionId}/occurrences")
    @ResponseStatus(HttpStatus.CREATED)
    BomCommandService.AddOccurrenceResult addOccurrence(
            @AuthenticationPrincipal RingFlowPrincipal principal,
            @PathVariable UUID projectId,
            @PathVariable UUID buildId,
            @PathVariable UUID bomVersionId,
            @Valid @RequestBody AddOccurrenceRequest body,
            HttpServletRequest request) {
        return commandService.addOccurrence(new AddOccurrenceCommand(
                principal.tenantId(), principal.actorId(), new ProjectId(projectId), buildId, bomVersionId,
                body.parentId(), body.partRef(), body.displayName(), new Quantity(body.quantity(), body.unit()),
                new Version(body.baseVersion()), correlation(request)));
    }

    @PatchMapping("/bom-versions/{bomVersionId}/occurrences/{occurrenceId}")
    BomCommandService.MutationResult updateOccurrence(
            @AuthenticationPrincipal RingFlowPrincipal principal,
            @PathVariable UUID projectId,
            @PathVariable UUID buildId,
            @PathVariable UUID bomVersionId,
            @PathVariable UUID occurrenceId,
            @Valid @RequestBody UpdateOccurrenceRequest body,
            HttpServletRequest request) {
        return commandService.updateOccurrence(new UpdateOccurrenceCommand(
                principal.tenantId(), principal.actorId(), new ProjectId(projectId), buildId, bomVersionId,
                occurrenceId, body.displayName(), new Quantity(body.quantity(), body.unit()),
                new Version(body.occurrenceVersion()), new Version(body.baseVersion()), correlation(request)));
    }

    @DeleteMapping("/bom-versions/{bomVersionId}/occurrences/{occurrenceId}")
    BomCommandService.MutationResult removeOccurrence(
            @AuthenticationPrincipal RingFlowPrincipal principal,
            @PathVariable UUID projectId,
            @PathVariable UUID buildId,
            @PathVariable UUID bomVersionId,
            @PathVariable UUID occurrenceId,
            @RequestParam @Positive long occurrenceVersion,
            @RequestParam @Positive long baseVersion,
            HttpServletRequest request) {
        return commandService.removeOccurrence(new RemoveOccurrenceCommand(
                principal.tenantId(), principal.actorId(), new ProjectId(projectId), buildId, bomVersionId,
                occurrenceId, new Version(occurrenceVersion), new Version(baseVersion), correlation(request)));
    }

    @PostMapping("/bom-versions/{bomVersionId}:validate")
    BomCommandService.ValidationResult validate(
            @AuthenticationPrincipal RingFlowPrincipal principal,
            @PathVariable UUID projectId,
            @PathVariable UUID buildId,
            @PathVariable UUID bomVersionId) {
        return commandService.validate(
                principal.tenantId(), principal.actorId(), new ProjectId(projectId), buildId, bomVersionId);
    }

    @PostMapping("/bom-versions/{bomVersionId}:publish")
    BomCommandService.PublishResult publish(
            @AuthenticationPrincipal RingFlowPrincipal principal,
            @PathVariable UUID projectId,
            @PathVariable UUID buildId,
            @PathVariable UUID bomVersionId,
            @Valid @RequestBody VersionRequest body,
            HttpServletRequest request) {
        return commandService.publish(new PublishBomCommand(
                principal.tenantId(), principal.actorId(), new ProjectId(projectId), buildId, bomVersionId,
                new Version(body.baseVersion()), correlation(request)));
    }

    private CorrelationId correlation(HttpServletRequest request) {
        try {
            var value = request.getHeader("X-Correlation-Id");
            return new CorrelationId(value == null ? UUID.randomUUID() : UUID.fromString(value));
        } catch (IllegalArgumentException ignored) {
            return new CorrelationId(UUID.randomUUID());
        }
    }

    record CreateDraftRequest(UUID basedOnVersionId) {}

    record AddOccurrenceRequest(
            UUID parentId,
            @NotBlank @Size(max = 160) String partRef,
            @NotBlank @Size(max = 240) String displayName,
            @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal quantity,
            @NotBlank @Size(max = 32) String unit,
            @Positive long baseVersion) {}

    record UpdateOccurrenceRequest(
            @NotBlank @Size(max = 240) String displayName,
            @NotNull @DecimalMin(value = "0", inclusive = false) BigDecimal quantity,
            @NotBlank @Size(max = 32) String unit,
            @Positive long occurrenceVersion,
            @Positive long baseVersion) {}

    record VersionRequest(@Positive long baseVersion) {}
}
