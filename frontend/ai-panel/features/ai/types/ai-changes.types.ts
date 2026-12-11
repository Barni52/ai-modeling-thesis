import type { RenderedRule } from "@mm/features/ai/types/rendered-rule.types";

export type ChangeTurnStatus = "tracked" | "barrier" | "reverted" | "revert_failed";

export type ChangeRowStatus = "added" | "removed" | "changed" | "unchanged" | "manual";

export type StructureRowKind = "feature" | "folder" | "attribute" | "variable";

export type FileChangeStatus = "existing" | "createdInRange" | "movedInRange" | "deletedInRange";

export type StructuralRuleType = "BASED_ON" | "CONSISTS_OF" | "INFLUENCES";

export type RevertOutcome = "reverted" | "failed";

export interface ChangeTurn {
  id: string;
  promptSnippet: string;
  startedAt: number;
  status: ChangeTurnStatus;
  acknowledged: boolean;
  revertible: boolean;
  barrierReason?: string;
  files: string[];
  infoOnly: boolean;
}

export interface PropChange {
  property: string;
  before?: unknown;
  after?: unknown;
}

export interface StructureRow {
  id: string;
  name: string;
  parentId?: string;
  kind: StructureRowKind;
  status: ChangeRowStatus;
  changedProps: PropChange[];
  depth: number;
}

export interface RulePreview {
  id: string;
  status: ChangeRowStatus;
  gloss: string;
  rendered?: RenderedRule;
  renderedBefore?: RenderedRule;
}

export interface StructuralRulePreview {
  type: StructuralRuleType;
  relatedName: string;
  status: ChangeRowStatus;
  detail?: string;
}

export interface TurnSideEffect {
  tool: string;
  detail?: string;
}

export interface FileChangePreview {
  filePath: string;
  fileStatus: FileChangeStatus;
  originalPath?: string;
  manualDrift: boolean;
  structure: StructureRow[];
  rules: RulePreview[];
  structuralRules: StructuralRulePreview[];
}

export interface ChangesPreview {
  anchorTurnId: string;
  coveredTurnIds: string[];
  revertible: boolean;
  blockedReason?: string;
  files: FileChangePreview[];
  notCovered: TurnSideEffect[];
}

export interface RevertFailure {
  filePath: string;
  error: string;
}

export interface RevertResult {
  outcome: RevertOutcome;
  failures: RevertFailure[];
  turns: ChangeTurn[];
}

export interface AiChangeMarkersFileEntry {
  filePath: string;
  elementIds: string[];
  ruleIds: string[];
}

export interface AiChangeMarkersResponse {
  files: AiChangeMarkersFileEntry[];
}
