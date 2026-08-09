package com.ringflow.bom.internal;

import com.ringflow.bom.api.BomConflictException;
import com.ringflow.sharedkernel.Version;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

final class BomVersionAggregate {

    private final UUID id;
    private final State state;
    private Version rowVersion;
    private final Map<UUID, Occurrence> occurrences = new LinkedHashMap<>();

    BomVersionAggregate(UUID id, State state, Version rowVersion) {
        this.id = id;
        this.state = state;
        this.rowVersion = rowVersion;
    }

    Occurrence add(UUID occurrenceId, UUID parentId, String partRef, Version baseVersion) {
        requireDraft(baseVersion);
        if (parentId != null && !occurrences.containsKey(parentId)) {
            throw new IllegalArgumentException("Parent occurrence does not exist");
        }
        int depth = parentId == null ? 0 : occurrences.get(parentId).depth() + 1;
        var path = parentId == null ? occurrenceId.toString() : occurrences.get(parentId).path() + "/" + occurrenceId;
        var occurrence = new Occurrence(occurrenceId, parentId, partRef, path, depth);
        occurrences.put(occurrenceId, occurrence);
        rowVersion = rowVersion.next();
        return occurrence;
    }

    Version rowVersion() {
        return rowVersion;
    }

    private void requireDraft(Version baseVersion) {
        if (state != State.DRAFT) {
            throw new BomConflictException("BOM_PUBLISHED_IMMUTABLE", "BOM version " + id + " is immutable");
        }
        if (!rowVersion.equals(baseVersion)) {
            throw new BomConflictException("BOM_VERSION_CONFLICT", "BOM base version is stale");
        }
    }

    enum State {
        DRAFT,
        PUBLISHED,
        SUPERSEDED
    }

    record Occurrence(UUID id, UUID parentId, String partRef, String path, int depth) {}
}
