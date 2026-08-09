package com.ringflow.project.internal;

import com.ringflow.identity.api.RingFlowPrincipal;
import com.ringflow.project.api.ProjectCatalogQuery;
import com.ringflow.sharedkernel.ProjectId;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
@Profile("!static-smoke")
class ProjectController {

    private final ProjectCatalogQuery catalogQuery;

    ProjectController(ProjectCatalogQuery catalogQuery) {
        this.catalogQuery = catalogQuery;
    }

    @GetMapping("/builds")
    List<ProjectCatalogQuery.BuildSummary> builds(
            @AuthenticationPrincipal RingFlowPrincipal principal, @PathVariable UUID projectId) {
        return catalogQuery.listBuilds(principal.tenantId(), principal.actorId(), new ProjectId(projectId));
    }
}
