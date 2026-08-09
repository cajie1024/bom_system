import { describe, expect, it } from "vitest";
import { normalizeProblem } from "./problemDetails";

describe("normalizeProblem", () => {
  it("preserves field paths and recovery information", () => {
    const result = normalizeProblem(
      {
        type: "/problems/validation",
        title: "Validation failed",
        status: 422,
        code: "VALIDATION_FAILED",
        messageKey: "validation.failed",
        correlationId: "30000000-0000-4000-8000-000000000003",
        recoveryAction: "RELOAD",
        fieldErrors: [
          {
            path: "items[0].quantity",
            code: "MIN",
            messageKey: "quantity.min",
          },
        ],
      },
      422,
    );

    expect(result).toMatchObject({
      code: "VALIDATION_FAILED",
      fieldErrors: [{ path: "items[0].quantity" }],
    });
  });

  it("retains a correlation id when an unknown problem shape is received", () => {
    expect(
      normalizeProblem(
        { correlationId: "30000000-0000-4000-8000-000000000004" },
        500,
      ),
    ).toEqual({
      type: "UNKNOWN_PROBLEM",
      status: 500,
      correlationId: "30000000-0000-4000-8000-000000000004",
    });
  });
});
