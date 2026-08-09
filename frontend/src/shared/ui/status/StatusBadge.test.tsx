import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { StatusBadge } from "./StatusBadge";

describe("StatusBadge", () => {
  it("renders a known status with text in addition to color", () => {
    render(<StatusBadge status="READY" />);

    expect(screen.getByText("已齐套")).toBeInTheDocument();
  });

  it("fails closed for an unknown wire value", () => {
    render(<StatusBadge status="FUTURE_SERVER_STATUS" />);

    expect(screen.getByText("未知状态")).toBeInTheDocument();
  });
});
