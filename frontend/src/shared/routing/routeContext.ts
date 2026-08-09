export const routeModes = [
  "dashboard",
  "bom",
  "schedule",
  "capacity",
  "equipment",
  "risk",
  "plan",
] as const;
export type RouteMode = (typeof routeModes)[number];

export const focusTypes = [
  "BOM_OCCURRENCE",
  "RISK",
  "EQUIPMENT",
  "PLAN_UNIT",
  "EVIDENCE",
] as const;
export type FocusType = (typeof focusTypes)[number];

export interface RouteContext {
  readonly projectId: string;
  readonly buildId: string;
  readonly mode: RouteMode;
  readonly bomVersionId?: string;
  readonly focus?: {
    readonly type: FocusType;
    readonly id: string;
    readonly source?: string;
  };
  readonly filters: readonly string[];
}

export type FocusResolution =
  | {
      readonly result: "RESOLVED";
      readonly targetType: FocusType;
      readonly targetId: string;
    }
  | { readonly result: "NO_RELATION" | "REMOVED" | "DENIED" };

const idPattern =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

export function parseRouteContext(url: URL): RouteContext | undefined {
  const match = /^\/projects\/([^/]+)\/builds\/([^/]+)\/([^/]+)\/?$/.exec(
    url.pathname,
  );
  if (!match) return undefined;
  const [, projectId, buildId, rawMode] = match;
  if (
    !projectId ||
    !buildId ||
    !idPattern.test(projectId) ||
    !idPattern.test(buildId)
  )
    return undefined;
  if (!routeModes.includes(rawMode as RouteMode)) return undefined;

  const bomVersionId = url.searchParams.get("version") ?? undefined;
  const focusType = url.searchParams.get("focusType");
  const focusId = url.searchParams.get("focusId");
  const source = url.searchParams.get("source") ?? undefined;
  const focus =
    focusType && focusId && focusTypes.includes(focusType as FocusType)
      ? {
          type: focusType as FocusType,
          id: focusId,
          ...(source ? { source } : {}),
        }
      : undefined;

  return {
    projectId,
    buildId,
    mode: rawMode as RouteMode,
    ...(bomVersionId && idPattern.test(bomVersionId) ? { bomVersionId } : {}),
    ...(focus ? { focus } : {}),
    filters: [
      ...new Set(url.searchParams.getAll("filter").filter(Boolean)),
    ].sort(),
  };
}

export function buildRoute(context: RouteContext): string {
  if (!idPattern.test(context.projectId) || !idPattern.test(context.buildId)) {
    throw new Error(
      "Route context requires stable UUID project and build identifiers",
    );
  }
  const query = new URLSearchParams();
  if (context.bomVersionId) query.set("version", context.bomVersionId);
  if (context.focus) {
    query.set("focusType", context.focus.type);
    query.set("focusId", context.focus.id);
    if (context.focus.source) query.set("source", context.focus.source);
  }
  [...new Set(context.filters)].sort().forEach((filter) => {
    query.append("filter", filter);
  });
  const suffix = query.size > 0 ? `?${query.toString()}` : "";
  return `/projects/${context.projectId}/builds/${context.buildId}/${context.mode}${suffix}`;
}

export function routeForFocus(
  current: RouteContext,
  targetMode: RouteMode,
  resolution: FocusResolution,
): string | undefined {
  if (resolution.result !== "RESOLVED") return undefined;
  return buildRoute({
    ...current,
    mode: targetMode,
    focus: {
      type: resolution.targetType,
      id: resolution.targetId,
      source: current.mode,
    },
  });
}
