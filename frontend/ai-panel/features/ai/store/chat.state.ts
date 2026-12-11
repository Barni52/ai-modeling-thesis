import type { ChangesPreview, ChangeTurn } from "@mm/features/ai/types/ai-changes.types";
import { DEFAULT_MODE_ID } from "@mm/features/ai/types/chat-mode.constants";
import type { ModeId } from "@mm/features/ai/types/chat-mode.types";
import type {
  ChatMessage,
  RestoredDraft,
  StreamingMessage,
} from "@mm/features/ai/types/chat.types";
import type { ModelSelection } from "@mm/features/ai/types/llm.types";
import type { TodoItem } from "@mm/features/ai/types/plan.types";

export interface ChatState {
  chatMessages: ChatMessage[];
  isResponseLoading: boolean;
  isStopping: boolean;
  streamingMessage: StreamingMessage | null;
  modeId: ModeId;
  selection: ModelSelection | undefined;
  restoredDraft: RestoredDraft | null;
  planDoc: string | null;
  todos: TodoItem[];
  isPlanRunning: boolean;
  changeTurns: ChangeTurn[];
  changesPreview: ChangesPreview | null;
  isChangesLoading: boolean;
}

export const INITIAL_CHAT_STATE: ChatState = {
  chatMessages: [],
  isResponseLoading: false,
  isStopping: false,
  streamingMessage: null,
  modeId: DEFAULT_MODE_ID,
  selection: undefined,
  restoredDraft: null,
  planDoc: null,
  todos: [],
  isPlanRunning: false,
  changeTurns: [],
  changesPreview: null,
  isChangesLoading: false,
};
