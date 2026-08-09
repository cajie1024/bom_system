import { capabilityPresentation } from "@/shared/session/SessionContext";
import { describe, expect, it } from "vitest";

describe("capabilityPresentation", () => {
  it("hides denied sensitive capabilities", () => {
    expect(capabilityPresentation(false, "sensitive")).toBe("hidden");
  });

  it("disables denied non-sensitive capabilities", () => {
    expect(capabilityPresentation(false, "normal")).toBe("disabled");
  });
});
