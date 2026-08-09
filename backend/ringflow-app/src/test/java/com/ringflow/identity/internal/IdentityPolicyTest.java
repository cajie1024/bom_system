package com.ringflow.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;

import com.ringflow.identity.api.AuthorizationRequest;
import com.ringflow.identity.api.Capability;
import com.ringflow.identity.api.ProjectRole;
import com.ringflow.identity.api.ResponsibilityGrade;
import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.ProjectId;
import com.ringflow.sharedkernel.TenantId;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class IdentityPolicyTest {

    private static final TenantId TENANT = new TenantId(UUID.fromString("11111111-1111-4111-8111-111111111111"));
    private static final ProjectId PROJECT = new ProjectId(UUID.fromString("22222222-2222-4222-8222-222222222222"));
    private static final ActorId ACTOR = new ActorId(UUID.fromString("33333333-3333-4333-8333-333333333333"));
    private final IdentityPolicy policy = new IdentityPolicy();

    @ParameterizedTest(name = "{0}")
    @MethodSource("roleDecisions")
    void applies_seven_identity_templates(
            String identity,
            ProjectRole role,
            ResponsibilityGrade grade,
            Capability capability,
            boolean expected) {
        var membership = membership(role, grade);
        var decision = policy.decide(request(capability, null), membership);
        assertThat(decision.allowed()).as(identity).isEqualTo(expected);
    }

    @Test
    void leader_cannot_review_own_submission() {
        var decision = policy.decide(
                request(Capability.FACT_REVIEW, ACTOR),
                membership(ProjectRole.RD, ResponsibilityGrade.LEADER));
        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reasonCode()).isEqualTo("FACT_REVIEW_SELF_FORBIDDEN");
    }

    @Test
    void platform_admin_without_membership_cannot_enter_a_project() {
        var decision = policy.decide(request(Capability.PROJECT_VIEW, null), null);
        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reasonCode()).isEqualTo("PROJECT_MEMBERSHIP_REQUIRED");
    }

    @Test
    void pm_can_publish_but_does_not_receive_exact_price_fields() {
        var decision = policy.decide(
                request(Capability.BOM_DRAFT_PUBLISH, null),
                membership(ProjectRole.PM, ResponsibilityGrade.STAFF));
        assertThat(decision.allowed()).isTrue();
        assertThat(decision.allowedFields()).doesNotContain("exactPrice");
    }

    private static Stream<Arguments> roleDecisions() {
        return Stream.of(
                Arguments.of("PM", ProjectRole.PM, ResponsibilityGrade.STAFF, Capability.PLAN_PUBLISH, true),
                Arguments.of("RD Staff", ProjectRole.RD, ResponsibilityGrade.STAFF, Capability.FACT_REVIEW, false),
                Arguments.of("RD Leader", ProjectRole.RD, ResponsibilityGrade.LEADER, Capability.FACT_REVIEW, true),
                Arguments.of("Procurement Staff", ProjectRole.PROCUREMENT, ResponsibilityGrade.STAFF, Capability.CAPACITY_EDIT, true),
                Arguments.of("Procurement Leader", ProjectRole.PROCUREMENT, ResponsibilityGrade.LEADER, Capability.FACT_REVIEW, true),
                Arguments.of("Project Admin", ProjectRole.ADMIN, ResponsibilityGrade.STAFF, Capability.MEMBER_ADMIN, true),
                Arguments.of("Project Admin business edit", ProjectRole.ADMIN, ResponsibilityGrade.STAFF, Capability.BOM_DRAFT_EDIT, false));
    }

    private AuthorizationRequest request(Capability capability, ActorId subject) {
        return new AuthorizationRequest(TENANT, ACTOR, PROJECT, capability, subject, null);
    }

    private Membership membership(ProjectRole role, ResponsibilityGrade grade) {
        return new Membership(TENANT, PROJECT, ACTOR, role, grade, "ELECTRONICS", Membership.State.ACTIVE);
    }
}
