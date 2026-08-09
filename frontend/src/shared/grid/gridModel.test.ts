import {
  flattenVisibleRows,
  reconcileSelection,
} from "@/shared/grid/gridModel";
import { describe, expect, it } from "vitest";

describe("grid model", () => {
  it("only exposes descendants of expanded rows", () => {
    const rows = [
      { id: "root", hasChildren: true },
      { id: "child", parentId: "root" },
      ...Array.from({ length: 50_000 }, (_, index) => ({
        id: `other-${String(index)}`,
      })),
    ];
    const collapsed = flattenVisibleRows(rows, new Set());
    const expanded = flattenVisibleRows(rows, new Set(["root"]));
    expect(collapsed.some(({ row }) => row.id === "child")).toBe(false);
    expect(expanded.some(({ row }) => row.id === "child")).toBe(true);
  });

  it("does not silently select another row when selection disappears", () => {
    const result = reconcileSelection(
      new Set(["removed"]),
      new Set(["remaining"]),
    );
    expect([...result.selected]).toEqual([]);
    expect(result.removed).toEqual(["removed"]);
  });
});
