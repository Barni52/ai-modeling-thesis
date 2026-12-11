import {
  ChangeDetectionStrategy,
  Component,
  computed,
  ElementRef,
  inject,
  input,
  output,
  signal,
  Signal,
} from "@angular/core";
import { FormsModule } from "@angular/forms";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { Translatable, TranslationKey } from "@merlin-ng-libs/sdk/util";
import { FALLBACK_PROVIDER_META, PROVIDER_META } from "@mm/features/ai/types/llm.constants";
import type {
  LlmProvider,
  PickedModel,
  ProviderCatalogEntry,
  ProviderMeta,
} from "@mm/features/ai/types/llm.types";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";

@Component({
  selector: "mm-model-picker",
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule, IconComponent, TranslatePipe],
  templateUrl: "./model-picker.component.html",
  styleUrl: "./model-picker.component.scss",
  host: { "(document:mousedown)": "onDocumentMouseDown($event)" },
})
export class ModelPickerComponent {
  readonly $catalog = input.required<ProviderCatalogEntry[]>();
  readonly $selectedProvider = input<LlmProvider | undefined>(undefined);
  readonly $selectedModel = input<string | undefined>(undefined);

  readonly picked = output<PickedModel>();
  readonly closed = output<void>();

  private readonly elementRef = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly $filter = signal<string>("");

  protected readonly $noMatches: Signal<Translatable> = computed(
    () => new TranslationKey("AI.CHAT_INPUT.MODEL_PICKER.NO_MATCHES", { filter: this.$filter() })
  );

  protected readonly $filteredCatalog: Signal<ProviderCatalogEntry[]> = computed(() => {
    const query = this.$filter().trim().toLowerCase();
    if (!query) {
      return this.$catalog();
    }
    return this.$catalog()
      .map((entry) => ({
        ...entry,
        models: entry.models.filter(
          (model) =>
            model.displayName.toLowerCase().includes(query) ||
            model.name.toLowerCase().includes(query) ||
            entry.providerDisplayName.toLowerCase().includes(query)
        ),
      }))
      .filter((entry) => entry.models.length > 0);
  });

  protected providerMeta(provider: LlmProvider): ProviderMeta {
    return PROVIDER_META[provider] ?? FALLBACK_PROVIDER_META;
  }

  protected isSelected(provider: LlmProvider, modelName: string): boolean {
    return this.$selectedProvider() === provider && this.$selectedModel() === modelName;
  }

  protected pick(provider: ProviderCatalogEntry, modelName: string): void {
    if (!provider.enabled) {
      return;
    }
    this.picked.emit({ provider: provider.provider, modelName });
  }

  protected onDocumentMouseDown(event: MouseEvent): void {
    const target = event.target;
    if (target instanceof Node && !this.elementRef.nativeElement.contains(target)) {
      this.closed.emit();
    }
  }
}
