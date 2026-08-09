export interface TreeGridRow {
  readonly id: string;
  readonly parentId?: string | null;
  readonly hasChildren?: boolean;
}

export interface VisibleGridRow<TRow extends TreeGridRow> {
  readonly row: TRow;
  readonly depth: number;
}

export function flattenVisibleRows<TRow extends TreeGridRow>(
  rows: readonly TRow[],
  expanded: ReadonlySet<string>,
): readonly VisibleGridRow<TRow>[] {
  const children = new Map<string | undefined, TRow[]>();
  for (const row of rows) {
    const parentId = row.parentId ?? undefined;
    const siblings = children.get(parentId) ?? [];
    siblings.push(row);
    children.set(parentId, siblings);
  }

  const visible: VisibleGridRow<TRow>[] = [];
  const append = (parentId: string | undefined, depth: number) => {
    for (const row of children.get(parentId) ?? []) {
      visible.push({ row, depth });
      if (expanded.has(row.id)) append(row.id, depth + 1);
    }
  };
  append(undefined, 0);
  return visible;
}

export function reconcileSelection(
  selectedIds: ReadonlySet<string>,
  currentIds: ReadonlySet<string>,
): {
  readonly selected: ReadonlySet<string>;
  readonly removed: readonly string[];
} {
  const selected = new Set<string>();
  const removed: string[] = [];
  for (const id of selectedIds) {
    if (currentIds.has(id)) selected.add(id);
    else removed.push(id);
  }
  return { selected, removed: removed.sort() };
}
