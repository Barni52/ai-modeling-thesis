import { Translatable } from "@merlin-ng-libs/sdk/util";

export type ModeId = "read" | "plan" | "agent";

export interface ChatMode {
  id: ModeId;
  name: Translatable;
  short: Translatable;
  desc: Translatable;
  icon: string;
  disabled?: boolean;
}
