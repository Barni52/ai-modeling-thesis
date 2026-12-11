import { Signal } from "@angular/core";
import type { ChangesPreview, ChangeTurn } from "@mm/features/ai/types/ai-changes.types";

export interface AiChangesDialogData {
  $turns: Signal<ChangeTurn[]>;
  $preview: Signal<ChangesPreview | null>;
  $isLoading: Signal<boolean>;
  selectAnchor: (turnId: string) => void;
  revert: (anchorTurnId: string) => void;
}
