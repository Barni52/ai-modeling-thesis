import { TranslationKey } from "@merlin-ng-libs/sdk/util";
import { ChatMode, ModeId } from "@mm/features/ai/types/chat-mode.types";

export const READ_CHAT_MODE: ChatMode = {
  id: "read",
  name: new TranslationKey("AI.CHAT_INPUT.MODES.READ.NAME"),
  short: new TranslationKey("AI.CHAT_INPUT.MODES.READ.SHORT"),
  desc: new TranslationKey("AI.CHAT_INPUT.MODES.READ.DESCRIPTION"),
  icon: "mm_eye",
};

export const CHAT_MODES: readonly ChatMode[] = [
  READ_CHAT_MODE,
  {
    id: "plan",
    name: new TranslationKey("AI.CHAT_INPUT.MODES.PLAN.NAME"),
    short: new TranslationKey("AI.CHAT_INPUT.MODES.PLAN.SHORT"),
    desc: new TranslationKey("AI.CHAT_INPUT.MODES.PLAN.DESCRIPTION"),
    icon: "mm_compass",
  },
  {
    id: "agent",
    name: new TranslationKey("AI.CHAT_INPUT.MODES.AGENT.NAME"),
    short: new TranslationKey("AI.CHAT_INPUT.MODES.AGENT.SHORT"),
    desc: new TranslationKey("AI.CHAT_INPUT.MODES.AGENT.DESCRIPTION"),
    icon: "mm_bolt",
  },
];

export const DEFAULT_CHAT_MODE: ChatMode = READ_CHAT_MODE;

export const DEFAULT_MODE_ID: ModeId = READ_CHAT_MODE.id;

export const VALID_MODE_IDS: readonly ModeId[] = ["read", "plan", "agent"];
