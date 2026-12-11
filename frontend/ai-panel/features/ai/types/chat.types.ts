import type { ModelSelection } from "@mm/features/ai/types/llm.types";
import type { RenderedRule } from "@mm/features/ai/types/rendered-rule.types";

export type ChatSenderType = "user" | "server" | "revert";

export interface ChatMessage {
  content: string;
  senderType: ChatSenderType;
  time: number;
  fileNames?: string[];
  rolledBack?: boolean;
  referencedRules?: RenderedRule[];
}

export interface RestoredDraft {
  text: string;
  files: File[];
}

export interface StreamingMessage {
  messageId: string;
  content: string;
  isFinal: boolean;
}

export interface ChatMessagePayload {
  text: string;
  files: File[];
  selection?: ModelSelection;
}
