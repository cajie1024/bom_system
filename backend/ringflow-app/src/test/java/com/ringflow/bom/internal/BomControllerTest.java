package com.ringflow.bom.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ringflow.bom.api.AddOccurrenceCommand;
import com.ringflow.bom.api.BomCommandService;
import com.ringflow.bom.api.BomWorkspaceQuery;
import com.ringflow.identity.api.RingFlowPrincipal;
import com.ringflow.sharedkernel.ActorId;
import com.ringflow.sharedkernel.TenantId;
import com.ringflow.sharedkernel.Version;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

class BomControllerTest {

    private static final UUID TENANT = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID ACTOR = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final UUID PROJECT = UUID.fromString("33333333-3333-4333-8333-333333333333");
    private static final UUID BUILD = UUID.fromString("55555555-5555-4555-8555-555555555555");
    private static final UUID VERSION = UUID.fromString("66666666-6666-4666-8666-666666666666");

    @Test
    void builds_add_command_only_from_authenticated_principal_and_route_scope() {
        var query = mock(BomWorkspaceQuery.class);
        var commands = mock(BomCommandService.class);
        var occurrenceId = UUID.randomUUID();
        when(commands.addOccurrence(any())).thenReturn(
                new BomCommandService.AddOccurrenceResult(occurrenceId, new Version(4), "INCOMPLETE"));
        var controller = new BomController(query, commands);
        var request = new MockHttpServletRequest();
        request.addHeader("X-Correlation-Id", "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");

        var result = controller.addOccurrence(
                principal(),
                PROJECT,
                BUILD,
                VERSION,
                new BomController.AddOccurrenceRequest(null, "P-100", "控制板", new BigDecimal("2"), "EA", 3),
                request);

        assertThat(result.occurrenceId()).isEqualTo(occurrenceId);
        var captor = ArgumentCaptor.forClass(AddOccurrenceCommand.class);
        verify(commands).addOccurrence(captor.capture());
        assertThat(captor.getValue().tenantId().value()).isEqualTo(TENANT);
        assertThat(captor.getValue().actorId().value()).isEqualTo(ACTOR);
        assertThat(captor.getValue().projectId().value()).isEqualTo(PROJECT);
        assertThat(captor.getValue().buildId()).isEqualTo(BUILD);
        assertThat(captor.getValue().bomVersionId()).isEqualTo(VERSION);
    }

    @Test
    void passes_authenticated_scope_to_workspace_query() {
        var query = mock(BomWorkspaceQuery.class);
        var commands = mock(BomCommandService.class);
        when(query.find(any(), any(), any(), any(), any())).thenReturn(Optional.of(workspace()));
        var controller = new BomController(query, commands);

        var result = controller.workspace(principal(), PROJECT, BUILD, VERSION);

        assertThat(result.bomVersion().id()).isEqualTo(VERSION);
        verify(query).find(new TenantId(TENANT), new ActorId(ACTOR), new com.ringflow.sharedkernel.ProjectId(PROJECT), BUILD, VERSION);
    }

    private RingFlowPrincipal principal() {
        return new RingFlowPrincipal(new TenantId(TENANT), new ActorId(ACTOR), 1);
    }

    private BomWorkspaceQuery.Workspace workspace() {
        return new BomWorkspaceQuery.Workspace(
                new BomWorkspaceQuery.Project(PROJECT, "Project", "Asia/Shanghai"),
                new BomWorkspaceQuery.Build(BUILD, "EVT", "EVT Build", java.time.LocalDate.of(2026, 10, 7)),
                new BomWorkspaceQuery.BomVersion(VERSION, 1, "DRAFT", 3),
                java.util.List.of(),
                new BomWorkspaceQuery.Actions(true, false));
    }
}
