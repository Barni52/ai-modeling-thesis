import { computed, Injectable, Signal, signal } from "@angular/core";
import { AiChangeMarkerFiles } from "@mm/core/data-access/ai-changes/ai-changes.types";

@Injectable({ providedIn: "root" })
export class AiChangesStore {
  private readonly $markerFiles = signal<AiChangeMarkerFiles>({});

  private readonly $changedElementIds: Signal<ReadonlySet<string>> = computed(() => {
    const ids = new Set<string>();
    for (const file of Object.values(this.$markerFiles())) {
      for (const id of file.elementIds) {
        ids.add(id);
      }
    }
    return ids;
  });

  private readonly $changedRuleIds: Signal<ReadonlySet<string>> = computed(() => {
    const ids = new Set<string>();
    for (const file of Object.values(this.$markerFiles())) {
      for (const id of file.ruleIds) {
        ids.add(id);
      }
    }
    return ids;
  });

  public readonly $unreviewedChangeCount: Signal<number> = computed(
    () => this.$changedElementIds().size + this.$changedRuleIds().size
  );

  public setMarkers(files: AiChangeMarkerFiles): void {
    this.$markerFiles.set(files ?? {});
  }

  public clearMarkers(): void {
    this.$markerFiles.set({});
  }

  public isElementChanged(referenceId: string | undefined): boolean {
    return referenceId !== undefined && this.$changedElementIds().has(referenceId);
  }

  public isRuleChanged(ruleId: string): boolean {
    return this.$changedRuleIds().has(ruleId);
  }
}
