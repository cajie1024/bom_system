package com.ringflow.identity.internal;

import com.ringflow.identity.api.AuthorizationDecision;
import com.ringflow.identity.api.AuthorizationRequest;
import com.ringflow.identity.api.Capability;
import com.ringflow.identity.api.ProjectRole;
import com.ringflow.identity.api.ResponsibilityGrade;
import java.util.EnumSet;
import java.util.Set;

final class IdentityPolicy {

    private static final Set<Capability> COMMON_VIEW = EnumSet.of(
            Capability.PROJECT_VIEW,
            Capability.BOM_VIEW,
            Capability.CAPACITY_VIEW,
            Capability.EQUIPMENT_VIEW,
            Capability.RISK_VIEW);

    AuthorizationDecision decide(AuthorizationRequest request, Membership membership) {
        if (request.projectId() == null || membership == null) {
            return AuthorizationDecision.deny("PROJECT_MEMBERSHIP_REQUIRED");
        }
        if (membership.state() != Membership.State.ACTIVE
                || !membership.tenantId().equals(request.tenantId())
                || !membership.projectId().equals(request.projectId())
                || !membership.actorId().equals(request.actorId())) {
            return AuthorizationDecision.deny("PROJECT_MEMBERSHIP_INACTIVE");
        }

        var capabilities = capabilitiesFor(membership);
        if (!capabilities.contains(request.capability())) {
            return AuthorizationDecision.deny("CAPABILITY_NOT_GRANTED");
        }
        if (request.capability() == Capability.FACT_REVIEW
                && request.subjectActorId() != null
                && request.subjectActorId().equals(request.actorId())) {
            return AuthorizationDecision.deny("FACT_REVIEW_SELF_FORBIDDEN");
        }
        if (request.requiredProfessionalScope() != null
                && !request.requiredProfessionalScope().equals(membership.professionalScope())) {
            return AuthorizationDecision.deny("PROFESSIONAL_SCOPE_MISMATCH");
        }

        return AuthorizationDecision.allow(fieldsFor(membership));
    }

    Set<Capability> capabilitiesFor(Membership membership) {
        var capabilities = EnumSet.copyOf(COMMON_VIEW);
        switch (membership.role()) {
            case PM -> capabilities.addAll(Set.of(
                    Capability.RISK_REPORT,
                    Capability.BOM_DRAFT_PUBLISH,
                    Capability.PLAN_PUBLISH,
                    Capability.MEMBER_ADMIN));
            case RD -> {
                capabilities.addAll(Set.of(
                        Capability.BOM_DRAFT_EDIT,
                        Capability.FACT_SUBMIT,
                        Capability.EVIDENCE_UPLOAD,
                        Capability.RISK_REPORT));
                if (membership.grade() == ResponsibilityGrade.LEADER) {
                    capabilities.add(Capability.FACT_REVIEW);
                }
            }
            case PROCUREMENT -> {
                capabilities.addAll(Set.of(
                        Capability.FACT_SUBMIT,
                        Capability.EVIDENCE_UPLOAD,
                        Capability.CAPACITY_EDIT,
                        Capability.EQUIPMENT_EDIT,
                        Capability.RISK_REPORT));
                if (membership.grade() == ResponsibilityGrade.LEADER) {
                    capabilities.add(Capability.FACT_REVIEW);
                }
            }
            case ADMIN -> capabilities.add(Capability.MEMBER_ADMIN);
            case UNKNOWN -> {
                return EnumSet.noneOf(Capability.class);
            }
        }
        return Set.copyOf(capabilities);
    }

    private Set<String> fieldsFor(Membership membership) {
        if (membership.role() == ProjectRole.PROCUREMENT) {
            return Set.of("basic", "supplier", "exactPrice");
        }
        return Set.of("basic", "supplierSummary");
    }
}
