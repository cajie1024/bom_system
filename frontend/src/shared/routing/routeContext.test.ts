import {
  buildRoute,
  parseRouteContext,
  routeForFocus,
} from "@/shared/routing/routeContext";
import { describe, expect, it } from "vitest";

const projectId = "20000000-0000-4000-8000-000000000001";
const buildId = "20000000-0000-4000-8000-000000000002";

describe("RouteContext", () => {
  it("normalizes filters and round trips object focus", () => {
    const route = buildRoute({
      projectId,
      buildId,
      mode: "bom",
      focus: { type: "BOM_OCCURRENCE", id: "occ-1", source: "risk" },
      filters: ["status:OPEN", "owner:ME", "status:OPEN"],
    });
    expect(
      parseRouteContext(new URL(route, "https://ringflow.test")),
    ).toMatchObject({
      mode: "bom",
      filters: ["owner:ME", "status:OPEN"],
      focus: { id: "occ-1", source: "risk" },
    });
  });

  it("does not invent a target when no relation exists", () => {
    expect(
      routeForFocus(
        { projectId, buildId, mode: "bom", filters: [] },
        "equipment",
        { result: "NO_RELATION" },
      ),
    ).toBeUndefined();
  });
});
