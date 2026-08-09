package com.ringflow.identity.internal;

import com.ringflow.identity.api.ProjectRole;
import com.ringflow.identity.api.ResponsibilityGrade;
import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;

record Membership(
        TenantId tenantId,
        ProjectId projectId,
        ActorId actorId,
        ProjectRole role,
        ResponsibilityGrade grade,
        String professionalScope,
        State state) {

    enum State {
        ACTIVE,
        SUSPENDED,
        REVOKED
    }
}
