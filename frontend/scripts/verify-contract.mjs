import { createHash } from "node:crypto";
import { execFileSync } from "node:child_process";
import { mkdir, readFile, writeFile } from "node:fs/promises";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { parseSchema } from "openapi-typescript/dist/lib/redoc.js";

const frontendRoot = resolve(dirname(fileURLToPath(import.meta.url)), "..");
const repositoryRoot = resolve(frontendRoot, "..");
const apiRoot = resolve(repositoryRoot, "api");
const schemaPath = resolve(apiRoot, "openapi.yaml");
const contractPath = resolve(apiRoot, "contract.json");

const fail = (message) => {
  throw new Error(message);
};

const pointerValue = (document, pointer) => {
  if (!pointer.startsWith("#/"))
    fail(`Only local schema pointers are supported: ${pointer}`);
  return pointer
    .slice(2)
    .split("/")
    .map((part) => part.replaceAll("~1", "/").replaceAll("~0", "~"))
    .reduce((value, part) => value?.[part], document);
};

const typeMatches = (value, type) => {
  if (type === "null") return value === null;
  if (type === "array") return Array.isArray(value);
  if (type === "object")
    return value !== null && typeof value === "object" && !Array.isArray(value);
  if (type === "integer") return Number.isInteger(value);
  if (type === "number")
    return typeof value === "number" && Number.isFinite(value);
  return typeof value === type;
};

const validateFormat = (value, format) => {
  if (format === "uuid")
    return /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(
      value,
    );
  if (format === "date-time")
    return !Number.isNaN(Date.parse(value)) && value.includes("T");
  if (format === "uri") {
    try {
      return Boolean(new URL(value).protocol);
    } catch {
      return false;
    }
  }
  if (format === "uri-reference") return !/\s/.test(value);
  return true;
};

const validateValue = (
  value,
  schema,
  document,
  location = "$",
  refStack = [],
) => {
  if (!schema || typeof schema !== "object") return [];
  if (schema.$ref) {
    if (refStack.includes(schema.$ref)) return [];
    const target = pointerValue(document, schema.$ref);
    if (!target) return [`${location}: unresolved reference ${schema.$ref}`];
    return validateValue(value, target, document, location, [
      ...refStack,
      schema.$ref,
    ]);
  }

  if (schema.oneOf || schema.anyOf) {
    const alternatives = schema.oneOf ?? schema.anyOf;
    const results = alternatives.map((candidate) =>
      validateValue(value, candidate, document, location, refStack),
    );
    const matches = results.filter((errors) => errors.length === 0).length;
    const valid = schema.oneOf ? matches === 1 : matches >= 1;
    return valid
      ? []
      : [
          `${location}: does not match ${schema.oneOf ? "exactly one" : "any"} allowed schema`,
        ];
  }

  const errors = [];
  if ("const" in schema && value !== schema.const)
    errors.push(
      `${location}: expected constant ${JSON.stringify(schema.const)}`,
    );
  if (schema.enum && !schema.enum.includes(value))
    errors.push(`${location}: value ${JSON.stringify(value)} is not in enum`);

  const allowedTypes = schema.type
    ? Array.isArray(schema.type)
      ? schema.type
      : [schema.type]
    : [];
  if (
    allowedTypes.length > 0 &&
    !allowedTypes.some((type) => typeMatches(value, type))
  ) {
    errors.push(`${location}: expected ${allowedTypes.join("|")}`);
    return errors;
  }
  if (value === null) return errors;

  if (typeof value === "string") {
    if (schema.minLength !== undefined && value.length < schema.minLength)
      errors.push(`${location}: shorter than minLength ${schema.minLength}`);
    if (schema.maxLength !== undefined && value.length > schema.maxLength)
      errors.push(`${location}: longer than maxLength ${schema.maxLength}`);
    if (schema.pattern && !new RegExp(schema.pattern).test(value))
      errors.push(`${location}: does not match ${schema.pattern}`);
    if (schema.format && !validateFormat(value, schema.format))
      errors.push(`${location}: invalid ${schema.format}`);
  }

  if (typeof value === "number") {
    if (schema.minimum !== undefined && value < schema.minimum)
      errors.push(`${location}: less than minimum ${schema.minimum}`);
    if (schema.maximum !== undefined && value > schema.maximum)
      errors.push(`${location}: greater than maximum ${schema.maximum}`);
  }

  if (Array.isArray(value)) {
    if (
      schema.uniqueItems &&
      new Set(value.map((item) => JSON.stringify(item))).size !== value.length
    )
      errors.push(`${location}: contains duplicate items`);
    value.forEach((item, index) =>
      errors.push(
        ...validateValue(
          item,
          schema.items,
          document,
          `${location}[${index}]`,
          refStack,
        ),
      ),
    );
  }

  if (value && typeof value === "object" && !Array.isArray(value)) {
    for (const required of schema.required ?? []) {
      if (!(required in value))
        errors.push(`${location}.${required}: required property is missing`);
    }
    for (const [key, child] of Object.entries(value)) {
      const propertySchema = schema.properties?.[key];
      if (propertySchema)
        errors.push(
          ...validateValue(
            child,
            propertySchema,
            document,
            `${location}.${key}`,
            refStack,
          ),
        );
      else if (schema.additionalProperties === false)
        errors.push(`${location}.${key}: additional property is forbidden`);
    }
  }

  return errors;
};

const loadYaml = async (contents, absoluteRef = schemaPath) => {
  const parsed = await parseSchema(contents, { absoluteRef });
  return parsed.parsed;
};

const verifyExamples = async (document) => {
  const contract = JSON.parse(await readFile(contractPath, "utf8"));
  if (!/^\d+\.\d+\.\d+$/.test(contract.contractVersion))
    fail("api/contract.json contractVersion must be semantic x.y.z");
  if (contract.contractVersion !== document.info?.version)
    fail("api/contract.json version must equal OpenAPI info.version");

  const fixtureHashes = {};
  for (const example of contract.examples) {
    const absolutePath = resolve(apiRoot, example.path);
    if (!absolutePath.startsWith(`${apiRoot}/`))
      fail(`Example escapes api directory: ${example.path}`);
    const contents = await readFile(absolutePath, "utf8");
    const value = JSON.parse(contents);
    const targetSchema = pointerValue(document, example.schema);
    if (!targetSchema) fail(`Unknown example schema ${example.schema}`);
    const errors = validateValue(value, targetSchema, document);
    if (errors.length > 0)
      fail(
        `${example.path} violates ${example.schema}:\n${errors.map((error) => `  - ${error}`).join("\n")}`,
      );
    fixtureHashes[example.path] = createHash("sha256")
      .update(contents)
      .digest("hex");
  }

  return { contract, fixtureHashes };
};

const comparePublishedSurface = (previous, current) => {
  const errors = [];
  const methods = [
    "get",
    "put",
    "post",
    "delete",
    "options",
    "head",
    "patch",
    "trace",
  ];
  for (const [path, oldPath] of Object.entries(previous.paths ?? {})) {
    const newPath = current.paths?.[path];
    if (!newPath) {
      errors.push(`published path removed: ${path}`);
      continue;
    }
    for (const method of methods) {
      const oldOperation = oldPath[method];
      if (!oldOperation) continue;
      const newOperation = newPath[method];
      if (!newOperation) {
        errors.push(
          `published operation removed: ${method.toUpperCase()} ${path}`,
        );
        continue;
      }
      if (
        oldOperation.operationId &&
        oldOperation.operationId !== newOperation.operationId
      )
        errors.push(`operationId changed: ${oldOperation.operationId}`);
      for (const response of Object.keys(oldOperation.responses ?? {})) {
        if (!(response in (newOperation.responses ?? {})))
          errors.push(
            `response ${response} removed from ${method.toUpperCase()} ${path}`,
          );
      }
    }
  }

  for (const [name, oldSchema] of Object.entries(
    previous.components?.schemas ?? {},
  )) {
    const newSchema = current.components?.schemas?.[name];
    if (!newSchema) {
      errors.push(`published schema removed: ${name}`);
      continue;
    }
    for (const property of Object.keys(oldSchema.properties ?? {})) {
      if (!(property in (newSchema.properties ?? {})))
        errors.push(`published field removed: ${name}.${property}`);
    }
    for (const enumValue of oldSchema.enum ?? []) {
      if (!(newSchema.enum ?? []).includes(enumValue))
        errors.push(`published enum value removed: ${name}.${enumValue}`);
    }
  }
  return errors;
};

const argumentsList = process.argv.slice(2);
const schemaContents = await readFile(schemaPath, "utf8");
const document = await loadYaml(schemaContents);
const { contract, fixtureHashes } = await verifyExamples(document);

const gitBaseIndex = argumentsList.indexOf("--git-base");
if (gitBaseIndex >= 0) {
  const gitBase = argumentsList[gitBaseIndex + 1];
  if (!gitBase) fail("--git-base requires a Git reference");
  let previousContents;
  try {
    previousContents = execFileSync(
      "git",
      ["show", `${gitBase}:api/openapi.yaml`],
      {
        cwd: repositoryRoot,
        encoding: "utf8",
        stdio: ["ignore", "pipe", "pipe"],
      },
    );
  } catch {
    console.log(
      `No published OpenAPI at ${gitBase}; treating ${contract.contractVersion} as the initial contract.`,
    );
  }
  if (previousContents) {
    const previous = await loadYaml(
      previousContents,
      `${gitBase}:api/openapi.yaml`,
    );
    const compatibilityErrors = comparePublishedSurface(previous, document);
    if (compatibilityErrors.length > 0)
      fail(
        `Breaking OpenAPI changes detected against ${gitBase}:\n${compatibilityErrors.map((error) => `  - ${error}`).join("\n")}`,
      );
  }
}

const artifactDirectory = resolve(repositoryRoot, ".artifacts");
await mkdir(artifactDirectory, { recursive: true });
const manifest = {
  contractVersion: contract.contractVersion,
  openapiSha256: createHash("sha256").update(schemaContents).digest("hex"),
  fixtures: fixtureHashes,
};
await writeFile(
  resolve(artifactDirectory, "contract-manifest.json"),
  `${JSON.stringify(manifest, null, 2)}\n`,
);
console.log(
  `Contract ${contract.contractVersion} verified: ${contract.examples.length} examples, OpenAPI ${manifest.openapiSha256.slice(0, 12)}.`,
);
