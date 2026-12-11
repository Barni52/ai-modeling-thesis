import { LlmProvider, ProviderMeta } from "@mm/features/ai/types/llm.types";

export const PROVIDER_META: Record<LlmProvider, ProviderMeta> = {
  GEMINI: { icon: "mm_provider_gemini" },
  OPENAI: { icon: "mm_provider_openai" },
  ANTHROPIC: { icon: "mm_provider_anthropic" },
  OLLAMA: { icon: "mm_provider_ollama" },
  DEEPSEEK: { icon: "mm_provider_deepseek" },
  MISTRAL: { icon: "mm_provider_mistral" },
};

export const FALLBACK_PROVIDER_META: ProviderMeta = { icon: "mm_unknown" };

export const PREFERRED_PROVIDER: LlmProvider = "DEEPSEEK";

export const VALID_PROVIDERS: readonly LlmProvider[] = [
  "GEMINI",
  "OPENAI",
  "ANTHROPIC",
  "OLLAMA",
  "DEEPSEEK",
  "MISTRAL",
];
