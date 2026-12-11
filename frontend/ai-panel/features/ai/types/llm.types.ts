export type LlmProvider = "GEMINI" | "OPENAI" | "ANTHROPIC" | "OLLAMA" | "DEEPSEEK" | "MISTRAL";

export interface ModelSelection {
  provider?: LlmProvider;
  modelName?: string;
}

export interface ModelEntry {
  name: string;
  displayName: string;
}

export interface ProviderCatalogEntry {
  provider: LlmProvider;
  providerDisplayName: string;
  models: ModelEntry[];
  toolCalling: "full" | "limited";
  enabled: boolean;
  streaming: boolean;
}

export interface ProviderMeta {
  icon: string;
}

export interface PickedModel {
  provider: LlmProvider;
  modelName: string;
}
