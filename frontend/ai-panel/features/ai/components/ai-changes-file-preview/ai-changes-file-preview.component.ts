import { ChangeDetectionStrategy, Component, computed, input, Signal, signal } from "@angular/core";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { AiChangesRuleRowComponent } from "@mm/features/ai/components/ai-changes-rule-row/ai-changes-rule-row.component";
import { AiChangesStructureSectionComponent } from "@mm/features/ai/components/ai-changes-structure-section/ai-changes-structure-section.component";
import { STRUCTURAL_RULE_KIND_ICONS } from "@mm/features/ai/types/ai-changes.constants";
import { FileChangePreview } from "@mm/features/ai/types/ai-changes.types";
import { InlineBannerComponent } from "@mm/shared/editor-components/inline-banner/inline-banner.component";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";

type PreviewSection = "structure" | "rules" | "structuralRules";

@Component({
  selector: "mm-ai-changes-file-preview",
  imports: [
    TranslatePipe,
    IconComponent,
    InlineBannerComponent,
    AiChangesStructureSectionComponent,
    AiChangesRuleRowComponent,
  ],
  templateUrl: "./ai-changes-file-preview.component.html",
  styleUrl: "./ai-changes-file-preview.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AiChangesFilePreviewComponent {
  readonly $file = input.required<FileChangePreview>();

  protected readonly structuralRuleIcons = STRUCTURAL_RULE_KIND_ICONS;

  protected readonly $selectedSection = signal<PreviewSection>("structure");

  protected readonly $structureCount: Signal<number> = computed(
    () => this.$file().structure.filter((row) => row.status !== "unchanged").length
  );

  protected readonly $rulesCount: Signal<number> = computed(
    () => this.$file().rules.filter((rule) => rule.status !== "unchanged").length
  );

  protected readonly $structuralRulesCount: Signal<number> = computed(
    () =>
      this.$file().structuralRules.filter((structural) => structural.status !== "unchanged")
        .length
  );

  protected selectSection(section: PreviewSection): void {
    this.$selectedSection.set(section);
  }
}
