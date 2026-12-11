import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  ElementRef,
  inject,
  input,
  OnInit,
  output,
  signal,
  Signal,
  viewChild,
} from "@angular/core";
import { FormsModule } from "@angular/forms";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { Translatable, TranslationKey } from "@merlin-ng-libs/sdk/util";
import { ModelPickerComponent } from "@mm/features/ai/components/chat-input/model-picker/model-picker.component";
import { AttachmentIconPipe } from "@mm/features/ai/pipes/attachment-icon.pipe";
import { AiFacadeService } from "@mm/features/ai/services/ai-facade.service";
import {
  ACCEPTED_ATTACHMENT_EXTENSIONS,
  MAX_ATTACHMENT_BYTES,
} from "@mm/features/ai/types/attachment.constants";
import { CHAT_MODES, DEFAULT_CHAT_MODE } from "@mm/features/ai/types/chat-mode.constants";
import { ChatMode, ModeId } from "@mm/features/ai/types/chat-mode.types";
import { ChatMessagePayload } from "@mm/features/ai/types/chat.types";
import { PREFERRED_PROVIDER, PROVIDER_META } from "@mm/features/ai/types/llm.constants";
import type {
  ModelSelection,
  PickedModel,
  ProviderCatalogEntry,
} from "@mm/features/ai/types/llm.types";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";
import { isDefined } from "@mm/shared/utils/is-defined";
import { take } from "rxjs";

const MAX_TEXTAREA_HEIGHT_PX = 240;

interface ModelPillView {
  icon: string;
  name: string;
  available: boolean;
}

@Component({
  changeDetection: ChangeDetectionStrategy.OnPush,
  selector: "mm-chat-input",
  imports: [FormsModule, ModelPickerComponent, IconComponent, TranslatePipe, AttachmentIconPipe],
  templateUrl: "./chat-input.component.html",
  styleUrl: "./chat-input.component.scss",
  host: {
    "(window:dragover)": "onWindowDragOver($event)",
    "(window:dragleave)": "onWindowDragLeave($event)",
    "(window:drop)": "onWindowDrop()",
  },
})
export class ChatInputComponent implements OnInit {
  readonly $selection = input<ModelSelection | undefined>(undefined);
  readonly $isResponseLoading = input<boolean>(false);
  readonly $isStopping = input<boolean>(false);

  readonly messageSent = output<ChatMessagePayload>();
  readonly stopRequested = output<void>();

  private readonly facade = inject(AiFacadeService);

  protected readonly chatModes = CHAT_MODES;
  protected readonly acceptAttr = ACCEPTED_ATTACHMENT_EXTENSIONS.join(",");

  protected readonly $modeId: Signal<ModeId> = this.facade.$modeId;

  protected readonly $text = signal<string>("");
  protected readonly $attachments = signal<File[]>([]);
  protected readonly $attachmentError = signal<Translatable | null>(null);
  protected readonly $isModelPickerOpen = signal<boolean>(false);
  protected readonly $isDragging = signal<boolean>(false);
  protected readonly $isWindowDragging = signal<boolean>(false);
  protected readonly $catalog = signal<ProviderCatalogEntry[]>([]);

  private readonly $currentSelection: Signal<ModelSelection | undefined> = this.facade.$selection;
  private readonly $messageInput = viewChild<ElementRef<HTMLTextAreaElement>>("messageInput");
  private readonly $fileInput = viewChild<ElementRef<HTMLInputElement>>("fileInput");

  protected readonly $currentMode: Signal<ChatMode> = computed(
    () => CHAT_MODES.find((mode) => mode.id === this.$modeId()) ?? DEFAULT_CHAT_MODE
  );

  protected readonly $selectedProvider = computed(() => this.$currentSelection()?.provider);
  protected readonly $selectedModelName = computed(() => this.$currentSelection()?.modelName);

  protected readonly $currentModelView: Signal<ModelPillView | null> = computed(() => {
    const selection = this.$currentSelection();
    if (!selection?.provider || !selection.modelName) {
      return null;
    }
    const provider = this.$catalog().find((entry) => entry.provider === selection.provider);
    const model = provider?.models.find((entry) => entry.name === selection.modelName);
    if (!provider || !model) {
      return null;
    }
    return {
      icon: PROVIDER_META[selection.provider].icon,
      name: model.displayName,
      available: provider.enabled,
    };
  });

  protected readonly $canSend: Signal<boolean> = computed(() => {
    if (this.$isResponseLoading()) {
      return false;
    }
    const hasContent = this.$text().trim().length > 0 || this.$attachments().length > 0;
    const modelView = this.$currentModelView();
    return hasContent && modelView !== null && modelView.available;
  });

  constructor() {
    effect(() => {
      const draft = this.facade.$restoredDraft();
      if (!draft) {
        return;
      }
      this.$text.set(draft.text);
      this.$attachments.set(draft.files);
      this.facade.clearRestoredDraft();
    });
  }

  ngOnInit(): void {
    this.facade
      .streamSupportedModels()
      .pipe(take(1))
      .subscribe((catalog) => {
        this.$catalog.set(catalog);
        this.applyInitialSelection(catalog);
      });
  }

  protected setMode(id: ModeId): void {
    const target = CHAT_MODES.find((mode) => mode.id === id);
    if (target?.disabled) {
      return;
    }
    this.facade.setModeId(id);
  }

  protected toggleModelPicker(): void {
    this.$isModelPickerOpen.update((open) => !open);
  }

  protected closeModelPicker(): void {
    this.$isModelPickerOpen.set(false);
  }

  protected onModelPicked(picked: PickedModel): void {
    this.facade.setSelection({ provider: picked.provider, modelName: picked.modelName });
    this.$isModelPickerOpen.set(false);
  }

  protected onInput(): void {
    const textarea = this.$messageInput()?.nativeElement;
    if (!textarea) {
      return;
    }
    this.$text.set(textarea.value);
    this.autosize(textarea);
  }

  protected onKeyDown(event: KeyboardEvent): void {
    if (event.key === "Enter" && !event.shiftKey) {
      event.preventDefault();
      this.send();
    }
  }

  protected openFilePicker(): void {
    this.$fileInput()?.nativeElement.click();
  }

  protected onFileSelected(): void {
    const fileInput = this.$fileInput()?.nativeElement;
    if (!fileInput) {
      return;
    }
    if (fileInput.files) {
      this.addFiles(Array.from(fileInput.files));
    }
    fileInput.value = "";
  }

  protected removeAttachment(index: number): void {
    this.$attachments.update((current) => current.filter((_file, position) => position !== index));
  }

  protected onWindowDragOver(event: DragEvent): void {
    if (this.hasDraggedFiles(event)) {
      event.preventDefault();
      this.$isWindowDragging.set(true);
    }
  }

  protected onWindowDragLeave(event: DragEvent): void {
    if (event.clientX === 0 || event.clientY === 0) {
      this.$isWindowDragging.set(false);
    }
  }

  protected onWindowDrop(): void {
    this.$isWindowDragging.set(false);
  }

  protected onDragOver(event: DragEvent): void {
    if (this.hasDraggedFiles(event)) {
      event.preventDefault();
      event.stopPropagation();
      this.$isDragging.set(true);
    }
  }

  protected onDragLeave(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.$isDragging.set(false);
  }

  protected onDrop(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.$isDragging.set(false);
    this.$isWindowDragging.set(false);
    if (event.dataTransfer?.files) {
      this.addFiles(Array.from(event.dataTransfer.files));
    }
  }

  protected stop(): void {
    this.stopRequested.emit();
  }

  protected send(): void {
    if (!this.$canSend()) {
      return;
    }
    this.messageSent.emit({
      text: this.$text().trim(),
      files: [...this.$attachments()],
      selection: this.$currentSelection(),
    });
    this.$text.set("");
    this.$attachments.set([]);
    this.$attachmentError.set(null);
    const textarea = this.$messageInput()?.nativeElement;
    if (textarea) {
      textarea.style.height = "auto";
    }
  }

  /**
   * The selection handed in via input wins, then whatever is already persisted, and only if
   * neither is still offered by the backend does a default get picked.
   */
  private applyInitialSelection(catalog: ProviderCatalogEntry[]): void {
    const fromInput = this.$selection();
    if (this.isOfferedByCatalog(catalog, fromInput)) {
      this.facade.setSelection(fromInput);
      return;
    }
    if (this.isOfferedByCatalog(catalog, this.$currentSelection())) {
      return;
    }
    const fallback = this.findDefaultSelection(catalog);
    if (isDefined(fallback)) {
      this.facade.setSelection(fallback);
    }
  }

  private isOfferedByCatalog(
    catalog: ProviderCatalogEntry[],
    selection: ModelSelection | undefined
  ): selection is ModelSelection {
    if (!selection?.provider || !selection.modelName) {
      return false;
    }
    const provider = catalog.find(
      (entry) => entry.provider === selection.provider && entry.enabled
    );
    return isDefined(provider?.models.find((model) => model.name === selection.modelName));
  }

  private findDefaultSelection(catalog: ProviderCatalogEntry[]): ModelSelection | undefined {
    const provider =
      catalog.find((entry) => entry.provider === PREFERRED_PROVIDER && entry.enabled) ??
      catalog.find((entry) => entry.enabled);
    const model = provider?.models[0];
    if (!provider || !model) {
      return undefined;
    }
    return { provider: provider.provider, modelName: model.name };
  }

  private autosize(textarea: HTMLTextAreaElement): void {
    textarea.style.height = "auto";
    textarea.style.height = `${Math.min(textarea.scrollHeight, MAX_TEXTAREA_HEIGHT_PX)}px`;
  }

  private hasDraggedFiles(event: DragEvent): boolean {
    const items = event.dataTransfer?.items;
    if (!items) {
      return false;
    }
    return Array.from(items).some((item) => item.kind === "file");
  }

  private addFiles(files: File[]): void {
    const accepted: File[] = [];
    let hadTooLarge = false;
    for (const file of files) {
      if (!this.isAcceptedExtension(file)) {
        continue;
      }
      if (file.size > MAX_ATTACHMENT_BYTES) {
        hadTooLarge = true;
        continue;
      }
      accepted.push(file);
    }
    if (accepted.length > 0) {
      this.$attachments.update((current) => [...current, ...accepted]);
      this.$attachmentError.set(null);
    }
    if (hadTooLarge) {
      this.$attachmentError.set(new TranslationKey("AI.CHAT_INPUT.FILE_TOO_LARGE"));
    }
  }

  private isAcceptedExtension(file: File): boolean {
    const name = file.name.toLowerCase();
    return ACCEPTED_ATTACHMENT_EXTENSIONS.some((extension) => name.endsWith(extension));
  }
}
