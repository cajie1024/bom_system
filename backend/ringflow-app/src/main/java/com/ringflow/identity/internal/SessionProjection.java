package com.ringflow.identity.internal;

import com.ringflow.identity.api.Capability;
import com.ringflow.identity.api.ProjectRole;
import com.ringflow.identity.api.ResponsibilityGrade;
import java.util.List;
import java.util.Set;
import java.util.UUID;

record SessionProjection(
        UserSummary user,
        long permissionVersion,
        List<ProjectMembershipSummary> memberships,
        Set<Capability> platformCapabilities) {

    SessionProjection {
        memberships = List.copyOf(memberships);
        platformCapabilities = Set.copyOf(platformCapabilities);
    }

    record UserSummary(UUID id, String displayName, String avatarUrl) {}

    record ProjectMembershipSummary(
            UUID projectId,
            String projectName,
            ProjectRole role,
            ResponsibilityGrade grade,
            Set<Capability> capabilities) {

        ProjectMembershipSummary {
            capabilities = Set.copyOf(capabilities);
        }
    }
}
