import { StructuralRuleType, StructureRowKind } from "@mm/features/ai/types/ai-changes.types";

export const STRUCTURE_KIND_ICONS: Record<StructureRowKind, string> = {
  feature: "mm_feature_structure_feature",
  folder: "mm_feature_structure_folder",
  attribute: "mm_feature_structure_attribute",
  variable: "mm_feature_structure_variable",
};

export const STRUCTURAL_RULE_KIND_ICONS: Record<StructuralRuleType, string> = {
  BASED_ON: "mm_rule_definition_based_on",
  CONSISTS_OF: "mm_rule_definition_consists_of",
  INFLUENCES: "mm_rule_definition_influences",
};

export const FILE_TAB_ICON = "mm_filetype_product";
