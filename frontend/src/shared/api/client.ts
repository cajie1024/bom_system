import type { components } from "@/shared/api/generated/schema";
import {
  normalizeProblem,
  type ProblemDetails,
  type UnknownProblem,
} from "@/shared/api/problem-details/problemDetails";

export type SessionProjection = components["schemas"]["SessionProjection"];
export type Capability = components["schemas"]["CapabilityAction"];
export type BuildSummary = components["schemas"]["BuildSummary"];
export type BomWorkspace = components["schemas"]["BomWorkspace"];
export type BomOccurrence = components["schemas"]["BomOccurrence"];
export type AddOccurrenceRequest =
  components["schemas"]["AddOccurrenceRequest"];
export type UpdateOccurrenceRequest =
  components["schemas"]["UpdateOccurrenceRequest"];
export type MutationResult = components["schemas"]["MutationResult"];
export type ValidationResult = components["schemas"]["ValidationResult"];
export type DraftResult = components["schemas"]["DraftResult"];
export type PublishResult = components["schemas"]["PublishResult"];

export interface RequestOptions {
  readonly signal?: AbortSignal;
  readonly ifMatch?: string;
  readonly idempotencyKey?: string;
  readonly csrfToken?: string;
}

export class ApiClientError extends Error {
  readonly problem: ProblemDetails | UnknownProblem;

  constructor(problem: ProblemDetails | UnknownProblem) {
    super("title" in problem ? problem.title : "Unknown API problem");
    this.name = "ApiClientError";
    this.problem = problem;
  }
}

export class ApiClient {
  async getSession(options: RequestOptions = {}): Promise<SessionProjection> {
    return this.request<SessionProjection>(
      "/api/v1/session",
      "GET",
      undefined,
      options,
    );
  }

  async listBuilds(projectId: string, options: RequestOptions = {}) {
    return this.request<BuildSummary[]>(
      `/api/v1/projects/${encodeURIComponent(projectId)}/builds`,
      "GET",
      undefined,
      options,
    );
  }

  async getBomWorkspace(
    projectId: string,
    buildId: string,
    bomVersionId?: string,
    options: RequestOptions = {},
  ) {
    const query = bomVersionId
      ? `?bomVersionId=${encodeURIComponent(bomVersionId)}`
      : "";
    return this.request<BomWorkspace>(
      `/api/v1/projects/${encodeURIComponent(projectId)}/builds/${encodeURIComponent(buildId)}/workbench${query}`,
      "GET",
      undefined,
      options,
    );
  }

  async createBomDraft(
    projectId: string,
    buildId: string,
    basedOnVersionId?: string,
  ) {
    return this.request<DraftResult>(
      `/api/v1/projects/${encodeURIComponent(projectId)}/builds/${encodeURIComponent(buildId)}/bom-drafts`,
      "POST",
      { basedOnVersionId: basedOnVersionId ?? null },
    );
  }

  async addOccurrence(
    projectId: string,
    buildId: string,
    bomVersionId: string,
    body: AddOccurrenceRequest,
  ) {
    return this.request<components["schemas"]["AddOccurrenceResult"]>(
      `/api/v1/projects/${encodeURIComponent(projectId)}/builds/${encodeURIComponent(buildId)}/bom-versions/${encodeURIComponent(bomVersionId)}/occurrences`,
      "POST",
      body,
    );
  }

  async updateOccurrence(
    projectId: string,
    buildId: string,
    bomVersionId: string,
    occurrenceId: string,
    body: UpdateOccurrenceRequest,
  ) {
    return this.request<MutationResult>(
      `/api/v1/projects/${encodeURIComponent(projectId)}/builds/${encodeURIComponent(buildId)}/bom-versions/${encodeURIComponent(bomVersionId)}/occurrences/${encodeURIComponent(occurrenceId)}`,
      "PATCH",
      body,
    );
  }

  async removeOccurrence(
    projectId: string,
    buildId: string,
    bomVersionId: string,
    occurrenceId: string,
    occurrenceVersion: number,
    baseVersion: number,
  ) {
    const query = new URLSearchParams({
      occurrenceVersion: String(occurrenceVersion),
      baseVersion: String(baseVersion),
    });
    return this.request<MutationResult>(
      `/api/v1/projects/${encodeURIComponent(projectId)}/builds/${encodeURIComponent(buildId)}/bom-versions/${encodeURIComponent(bomVersionId)}/occurrences/${encodeURIComponent(occurrenceId)}?${query.toString()}`,
      "DELETE",
    );
  }

  async validateBom(projectId: string, buildId: string, bomVersionId: string) {
    return this.request<ValidationResult>(
      `/api/v1/projects/${encodeURIComponent(projectId)}/builds/${encodeURIComponent(buildId)}/bom-versions/${encodeURIComponent(bomVersionId)}:validate`,
      "POST",
    );
  }

  async publishBom(
    projectId: string,
    buildId: string,
    bomVersionId: string,
    baseVersion: number,
  ) {
    return this.request<PublishResult>(
      `/api/v1/projects/${encodeURIComponent(projectId)}/builds/${encodeURIComponent(buildId)}/bom-versions/${encodeURIComponent(bomVersionId)}:publish`,
      "POST",
      { baseVersion },
    );
  }

  async request<TResponse>(
    path: string,
    method: "GET" | "POST" | "PUT" | "PATCH" | "DELETE",
    body?: unknown,
    options: RequestOptions = {},
  ): Promise<TResponse> {
    const headers = new Headers({
      Accept: "application/json, application/problem+json",
    });
    if (body !== undefined) headers.set("Content-Type", "application/json");
    if (options.ifMatch) headers.set("If-Match", options.ifMatch);
    if (options.idempotencyKey)
      headers.set("Idempotency-Key", options.idempotencyKey);
    const csrfToken = options.csrfToken ?? csrfTokenFromCookie();
    if (csrfToken && method !== "GET") headers.set("X-XSRF-TOKEN", csrfToken);

    const response = await fetch(path, {
      method,
      headers,
      credentials: "same-origin",
      ...(options.signal ? { signal: options.signal } : {}),
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    });
    if (!response.ok) {
      const responseBody: unknown = await response
        .json()
        .catch(() => undefined);
      throw new ApiClientError(normalizeProblem(responseBody, response.status));
    }
    if (response.status === 204) return undefined as TResponse;
    return (await response.json()) as TResponse;
  }
}

function csrfTokenFromCookie(): string | undefined {
  if (typeof document === "undefined") return undefined;
  const value = document.cookie
    .split(";")
    .map((part) => part.trim())
    .find((part) => part.startsWith("XSRF-TOKEN="))
    ?.slice("XSRF-TOKEN=".length);
  return value ? decodeURIComponent(value) : undefined;
}

export const apiClient = new ApiClient();
