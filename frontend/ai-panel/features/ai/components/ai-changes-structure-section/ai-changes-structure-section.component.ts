import { ChangeDetectionStrategy, Component, computed, input, Signal, signal } from "@angular/core";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { TranslationKey } from "@merlin-ng-libs/sdk/util";
import { STRUCTURE_KIND_ICONS } from "@mm/features/ai/types/ai-changes.constants";
import { StructureRow } from "@mm/features/ai/types/ai-changes.types";
import { filterStructureRowsToChanges } from "@mm/features/ai/util/changes-structure-filter.util";
import { CheckboxComponent } from "@mm/shared/checkboxes/checkbox/checkbox.component";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";

@Component({
  selector: "mm-ai-changes-structure-section",
  imports: [TranslatePipe, IconComponent, CheckboxComponent],
  templateUrl: "./ai-changes-structure-section.component.html",
  styleUrl: "./ai-changes-structure-section.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AiChangesStructureSectionComponent {
  readonly $rows = input.required<StructureRow[]>();

  protected readonly kindIcons = STRUCTURE_KIND_ICONS;
  protected readonly showUnchangedLabel = new TranslationKey("AI.CHANGES.SHOW_UNCHANGED");

  protected readonly $showUnchanged = signal(false);

  protected readonly $visibleRows: Signal<StructureRow[]> = computed(() =>
    this.$showUnchanged() ? this.$rows() : filterStructureRowsToChanges(this.$rows())
  );

  protected onShowUnchangedToggled(selected: boolean): void {
    this.$showUnchanged.set(selected);
  }

  protected propLabel(property: string, before: unknown, after: unknown): string {
    return `${property}: ${this.propValue(before)} → ${this.propValue(after)}`;
  }

  private propValue(value: unknown): string {
    if (value === null || value === undefined) {
      return "—";
    }
    return typeof value === "object" ? JSON.stringify(value) : String(value);
  }
}
