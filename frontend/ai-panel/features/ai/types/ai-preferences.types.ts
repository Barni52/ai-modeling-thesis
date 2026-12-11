import type { ModeId } from "@mm/features/ai/types/chat-mode.types";
import type { ModelSelection } from "@mm/features/ai/types/llm.types";

export interface PersistedAiPreferences {
  modeId?: ModeId;
  selection?: ModelSelection;
}
