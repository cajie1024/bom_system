export interface FieldError {
  readonly path: string;
  readonly code: string;
  readonly messageKey: string;
}

export interface ProblemDetails {
  readonly type: string;
  readonly title: string;
  readonly status: number;
  readonly code: string;
  readonly messageKey: string;
  readonly correlationId: string;
  readonly detail?: string;
  readonly fieldErrors?: readonly FieldError[];
  readonly recoveryAction?: string;
}

export interface UnknownProblem {
  readonly type: "UNKNOWN_PROBLEM";
  readonly status: number;
  readonly correlationId?: string;
}

export function normalizeProblem(
  value: unknown,
  status: number,
): ProblemDetails | UnknownProblem {
  if (!isRecord(value)) {
    return { type: "UNKNOWN_PROBLEM", status };
  }

  const correlationId = value.correlationId;
  if (
    typeof value.type !== "string" ||
    typeof value.title !== "string" ||
    typeof value.status !== "number" ||
    typeof value.code !== "string" ||
    typeof value.messageKey !== "string" ||
    typeof correlationId !== "string"
  ) {
    return {
      type: "UNKNOWN_PROBLEM",
      status,
      ...(typeof correlationId === "string" ? { correlationId } : {}),
    };
  }

  return {
    type: value.type,
    title: value.title,
    status: value.status,
    code: value.code,
    messageKey: value.messageKey,
    correlationId,
    ...(typeof value.detail === "string" ? { detail: value.detail } : {}),
    ...(typeof value.recoveryAction === "string"
      ? { recoveryAction: value.recoveryAction }
      : {}),
    ...(Array.isArray(value.fieldErrors)
      ? { fieldErrors: value.fieldErrors.filter(isFieldError) }
      : {}),
  };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isFieldError(value: unknown): value is FieldError {
  return (
    isRecord(value) &&
    typeof value.path === "string" &&
    typeof value.code === "string" &&
    typeof value.messageKey === "string"
  );
}
