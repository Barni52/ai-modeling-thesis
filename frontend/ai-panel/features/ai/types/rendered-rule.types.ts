import { RuletreeRule } from "@mm/core/api/types/ruletree-api.types";

export interface RenderedRuleElementMeta {
  name: string;
  parentName?: string;
  kind?: string;
}

export interface RenderedRule {
  markerId: string;
  graph: RuletreeRule;
  expression: string;
  gloss: string;
  metadata: Record<string, RenderedRuleElementMeta>;
}
