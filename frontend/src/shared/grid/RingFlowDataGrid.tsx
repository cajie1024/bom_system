import { useVirtualizer } from "@tanstack/react-virtual";
import { useMemo, useRef, type ReactNode } from "react";
import { flattenVisibleRows, type TreeGridRow } from "@/shared/grid/gridModel";

export interface GridColumn<TRow> {
  readonly id: string;
  readonly header: string;
  readonly width?: number;
  readonly render: (row: TRow) => ReactNode;
}

interface RingFlowDataGridProps<TRow extends TreeGridRow> {
  readonly rows: readonly TRow[];
  readonly columns: readonly GridColumn<TRow>[];
  readonly expandedIds: ReadonlySet<string>;
  readonly selectedIds: ReadonlySet<string>;
  readonly onSelect: (rowId: string) => void;
  readonly height?: number;
}

export function RingFlowDataGrid<TRow extends TreeGridRow>({
  rows,
  columns,
  expandedIds,
  selectedIds,
  onSelect,
  height = 560,
}: RingFlowDataGridProps<TRow>) {
  const viewportRef = useRef<HTMLDivElement>(null);
  const visibleRows = useMemo(
    () => flattenVisibleRows(rows, expandedIds),
    [rows, expandedIds],
  );
  const virtualizer = useVirtualizer({
    count: visibleRows.length,
    getScrollElement: () => viewportRef.current,
    estimateSize: () => 40,
    overscan: 8,
  });

  return (
    <div className="rf-grid" role="grid" aria-rowcount={visibleRows.length}>
      <div className="rf-grid-header" role="row">
        {columns.map((column) => (
          <div
            key={column.id}
            role="columnheader"
            style={{ width: column.width ?? 180 }}
          >
            {column.header}
          </div>
        ))}
      </div>
      <div
        ref={viewportRef}
        className="rf-grid-viewport"
        style={{ height }}
        tabIndex={0}
      >
        <div
          style={{ height: virtualizer.getTotalSize(), position: "relative" }}
        >
          {virtualizer.getVirtualItems().map((virtualRow) => {
            const item = visibleRows[virtualRow.index];
            if (!item) return null;
            return (
              <div
                key={item.row.id}
                role="row"
                aria-rowindex={virtualRow.index + 1}
                aria-selected={selectedIds.has(item.row.id)}
                className="rf-grid-row"
                style={{
                  transform: `translateY(${String(virtualRow.start)}px)`,
                }}
                onClick={() => {
                  onSelect(item.row.id);
                }}
              >
                {columns.map((column, columnIndex) => (
                  <div
                    key={column.id}
                    role="gridcell"
                    style={{
                      width: column.width ?? 180,
                      ...(columnIndex === 0
                        ? { paddingInlineStart: 12 + item.depth * 20 }
                        : {}),
                    }}
                  >
                    {column.render(item.row)}
                  </div>
                ))}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
