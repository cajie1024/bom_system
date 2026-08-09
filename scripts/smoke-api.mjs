#!/usr/bin/env node

import process from "node:process";

const baseUrl = process.env.RINGFLOW_BASE_URL ?? "http://127.0.0.1:8080";

const assert = (condition, message) => {
  if (!condition) throw new Error(message);
};

class BrowserSession {
  cookies = new Map();

  async login(persona = "rd-leader") {
    const response = await fetch(
      `${baseUrl}/oauth/feishu/login?returnTo=%2F&persona=${encodeURIComponent(persona)}`,
      { redirect: "manual" },
    );
    this.captureCookies(response);
    assert(response.status === 302, `Expected login redirect, received ${response.status}`);
  }

  async request(path, { method = "GET", body, expected = 200 } = {}) {
    const headers = new Headers({ Accept: "application/json, application/problem+json" });
    if (this.cookies.size > 0) {
      headers.set(
        "Cookie",
        [...this.cookies].map(([name, value]) => `${name}=${value}`).join("; "),
      );
    }
    const csrf = this.cookies.get("XSRF-TOKEN");
    if (method !== "GET" && csrf) headers.set("X-XSRF-TOKEN", decodeURIComponent(csrf));
    if (body !== undefined) headers.set("Content-Type", "application/json");
    const response = await fetch(`${baseUrl}${path}`, {
      method,
      headers,
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    });
    this.captureCookies(response);
    const value = await response.json().catch(() => undefined);
    assert(
      response.status === expected,
      `${method} ${path}: expected ${expected}, received ${response.status}: ${JSON.stringify(value)}`,
    );
    return value;
  }

  captureCookies(response) {
    const values = response.headers.getSetCookie?.() ?? [];
    for (const value of values) {
      const pair = value.split(";", 1)[0];
      const separator = pair.indexOf("=");
      if (separator > 0) this.cookies.set(pair.slice(0, separator), pair.slice(separator + 1));
    }
  }
}

const anonymous = new BrowserSession();
await anonymous.request("/api/v1/session", { expected: 401 });

const rd = new BrowserSession();
await rd.login();
const session = await rd.request("/api/v1/session");
assert(session.memberships?.length > 0, "Fixture member must have a project membership");
assert(rd.cookies.has("XSRF-TOKEN"), "Authenticated GET must establish a CSRF cookie");
const projectId = session.memberships[0].projectId;
const builds = await rd.request(`/api/v1/projects/${projectId}/builds`);
assert(builds.length > 0, "Fixture project must have an active build");
const buildId = builds[0].id;
let workspace = await rd.request(`/api/v1/projects/${projectId}/builds/${buildId}/workbench`);
assert(workspace.actions.canEdit === true, "RD Leader fixture must edit a Draft BOM");
const parent = workspace.occurrences[0];
assert(parent, "Fixture BOM must contain a root occurrence");

const suffix = Date.now().toString(36);
const created = await rd.request(
  `/api/v1/projects/${projectId}/builds/${buildId}/bom-versions/${workspace.bomVersion.id}/occurrences`,
  {
    method: "POST",
    expected: 201,
    body: {
      parentId: parent.id,
      partRef: `SMOKE-${suffix}`,
      displayName: "联调烟测子项",
      quantity: 2,
      unit: "EA",
      baseVersion: workspace.bomVersion.rowVersion,
    },
  },
);

workspace = await rd.request(
  `/api/v1/projects/${projectId}/builds/${buildId}/workbench?bomVersionId=${workspace.bomVersion.id}`,
);
const occurrence = workspace.occurrences.find((item) => item.id === created.occurrenceId);
assert(occurrence, "Created occurrence must be visible in the workspace projection");
const staleVersion = occurrence.rowVersion;
const updated = await rd.request(
  `/api/v1/projects/${projectId}/builds/${buildId}/bom-versions/${workspace.bomVersion.id}/occurrences/${occurrence.id}`,
  {
    method: "PATCH",
    body: {
      displayName: "联调烟测子项（已修改）",
      quantity: 3,
      unit: "EA",
      occurrenceVersion: occurrence.rowVersion,
      baseVersion: workspace.bomVersion.rowVersion,
    },
  },
);

await rd.request(
  `/api/v1/projects/${projectId}/builds/${buildId}/bom-versions/${workspace.bomVersion.id}/occurrences/${occurrence.id}`,
  {
    method: "PATCH",
    expected: 409,
    body: {
      displayName: "不应覆盖",
      quantity: 9,
      unit: "EA",
      occurrenceVersion: staleVersion,
      baseVersion: workspace.bomVersion.rowVersion,
    },
  },
);

await rd.request(
  `/api/v1/projects/${projectId}/builds/${buildId}/bom-versions/${workspace.bomVersion.id}/occurrences/${occurrence.id}?occurrenceVersion=${updated.occurrenceRowVersion.value}&baseVersion=${updated.bomRowVersion.value}`,
  { method: "DELETE" },
);
const validation = await rd.request(
  `/api/v1/projects/${projectId}/builds/${buildId}/bom-versions/${workspace.bomVersion.id}:validate`,
  { method: "POST" },
);
assert(validation.valid === true, "Fixture BOM must validate after smoke cleanup");

const pm = new BrowserSession();
await pm.login("pm");
const pmSession = await pm.request("/api/v1/session");
const pmProjectId = pmSession.memberships[0].projectId;
const pmBuilds = await pm.request(`/api/v1/projects/${pmProjectId}/builds`);
const pmWorkspace = await pm.request(
  `/api/v1/projects/${pmProjectId}/builds/${pmBuilds[0].id}/workbench`,
);
assert(pmWorkspace.actions.canEdit === false, "PM must not edit BOM structure");
assert(pmWorkspace.actions.canPublish === true, "PM must receive the explicit publish action");

console.log(
  `API smoke passed: auth, CSRF, project/build, BOM query/add/update/conflict/delete/validate and PM separation at ${baseUrl}.`,
);
