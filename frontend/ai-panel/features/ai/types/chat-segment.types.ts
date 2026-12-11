import type { RenderedRule } from "@mm/features/ai/types/rendered-rule.types";

export type ChatSegment = { kind: "markdown"; text: string } | { kind: "rule"; markerId: string };

export type ResolvedChatSegment =
  | { kind: "markdown"; text: string }
  | { kind: "rule"; rule: RenderedRule | undefined };
