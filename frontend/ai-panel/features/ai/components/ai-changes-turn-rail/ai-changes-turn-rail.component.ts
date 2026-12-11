import { ChangeDetectionStrategy, Component, computed, input, output, Signal } from "@angular/core";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { Translatable, TranslationKey } from "@merlin-ng-libs/sdk/util";
import { ChangeTurn } from "@mm/features/ai/types/ai-changes.types";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";
import { FormatIsoDateTimeInTimeZonePipe } from "@mm/shared/pipes/format-pipes/format-iso-date-time-in-time-zone.pipe";

const LOCK_ICON = "mm_feature_structure_lock";

interface TurnRailEntry {
  turn: ChangeTurn;
  startedAtIso: string;
  filesLabel: Translatable | null;
  selectable: boolean;
  covered: boolean;
  anchor: boolean;
}

@Component({
  selector: "mm-ai-changes-turn-rail",
  imports: [TranslatePipe, IconComponent, FormatIsoDateTimeInTimeZonePipe],
  templateUrl: "./ai-changes-turn-rail.component.html",
  styleUrl: "./ai-changes-turn-rail.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AiChangesTurnRailComponent {
  readonly $turns = input.required<ChangeTurn[]>();
  readonly $anchorTurnId = input.required<string | null>();
  readonly $coveredTurnIds = input.required<string[]>();
  readonly $disabled = input.required<boolean>();

  readonly anchorSelected = output<ChangeTurn>();

  protected readonly lockIcon = LOCK_ICON;

  protected readonly $entries: Signal<TurnRailEntry[]> = computed(() => this.buildEntries());

  protected onTurnClicked(entry: TurnRailEntry): void {
    if (entry.selectable && !entry.anchor && !this.$disabled()) {
      this.anchorSelected.emit(entry.turn);
    }
  }

  private buildEntries(): TurnRailEntry[] {
    const anchorTurnId = this.$anchorTurnId();
    const coveredTurnIds = new Set(this.$coveredTurnIds());
    return this.$turns().map((turn) => ({
      turn,
      startedAtIso: new Date(turn.startedAt).toISOString(),
      filesLabel: this.buildFilesLabel(turn),
      selectable: turn.status === "tracked" || turn.status === "revert_failed",
      covered: coveredTurnIds.has(turn.id),
      anchor: turn.id === anchorTurnId,
    }));
  }

  private buildFilesLabel(turn: ChangeTurn): Translatable | null {
    const count = turn.files.length;
    if (count === 0) {
      return null;
    }
    return count === 1
      ? new TranslationKey("AI.CHANGES.FILE_COUNT_ONE")
      : new TranslationKey("AI.CHANGES.FILE_COUNT", { count });
  }
}
