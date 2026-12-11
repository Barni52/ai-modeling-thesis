export interface AiChangedIds {
  elementIds: string[];
  ruleIds: string[];
}

export type AiChangeMarkerFiles = Record<string, AiChangedIds>;
