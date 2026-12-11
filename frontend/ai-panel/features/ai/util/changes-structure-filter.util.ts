import { StructureRow } from "@mm/features/ai/types/ai-changes.types";
import { isDefined } from "@mm/shared/utils/is-defined";

export function filterStructureRowsToChanges(rows: StructureRow[]): StructureRow[] {
  const byId = new Map(rows.map((row) => [row.id, row]));
  const keep = new Set<string>();
  for (const row of rows) {
    if (row.status === "unchanged") {
      continue;
    }
    let current: StructureRow | undefined = row;
    while (isDefined(current) && !keep.has(current.id)) {
      keep.add(current.id);
      current = isDefined(current.parentId) ? byId.get(current.parentId) : undefined;
    }
  }
  return rows.filter((row) => keep.has(row.id));
}
