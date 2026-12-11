import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  Signal,
  signal,
} from "@angular/core";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { DIALOG_DATA } from "@merlin-ng-libs/sdk/dialog";
import { Translatable, TranslationKey } from "@merlin-ng-libs/sdk/util";
import { AiChangesFilePreviewComponent } from "@mm/features/ai/components/ai-changes-file-preview/ai-changes-file-preview.component";
import { AiChangesTurnRailComponent } from "@mm/features/ai/components/ai-changes-turn-rail/ai-changes-turn-rail.component";
import { FILE_TAB_ICON } from "@mm/features/ai/types/ai-changes.constants";
import {
  ChangeTurn,
  FileChangePreview,
  TurnSideEffect,
} from "@mm/features/ai/types/ai-changes.types";
import { AiChangesDialogData } from "@mm/features/ai/types/dialog-data.types";
import { DialogContentComponent } from "@mm/shared/dialog/dialog-content/dialog-content.component";
import { DefaultDialogController } from "@mm/shared/dialog/dialog-controller/default-dialog-controller";
import { DefaultDialogControllerConfigBuilder } from "@mm/shared/dialog/dialog-controller/default-dialog-controller-config";
import { DialogFooterComponent } from "@mm/shared/dialog/dialog-footer/dialog-footer.component";
import { DialogHeaderComponent } from "@mm/shared/dialog/dialog-header/dialog-header.component";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";
import { isDefined } from "@mm/shared/utils/is-defined";

const RULETREE_FILE_SUFFIX = /\.ruletree$/;

@Component({
  selector: "mm-ai-changes-dialog",
  imports: [
    DialogHeaderComponent,
    DialogContentComponent,
    DialogFooterComponent,
    IconComponent,
    TranslatePipe,
    AiChangesFilePreviewComponent,
    AiChangesTurnRailComponent,
  ],
  templateUrl: "./ai-changes-dialog.component.html",
  styleUrl: "./ai-changes-dialog.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AiChangesDialogComponent {
  protected readonly data = inject<AiChangesDialogData>(DIALOG_DATA);

  protected readonly fileTabIcon = FILE_TAB_ICON;

  protected readonly $turns: Signal<ChangeTurn[]> = this.data.$turns;

  protected readonly $anchorTurnId: Signal<string | null> = computed(
    () => this.data.$preview()?.anchorTurnId ?? null
  );

  protected readonly $coveredTurnIds: Signal<string[]> = computed(
    () => this.data.$preview()?.coveredTurnIds ?? []
  );

  private readonly $selectedFilePath = signal<string | null>(null);

  protected readonly $files: Signal<FileChangePreview[]> = computed(
    () => this.data.$preview()?.files ?? []
  );

  protected readonly $selectedFile: Signal<FileChangePreview | undefined> = computed(() => {
    const files = this.$files();
    const selected = files.find((file) => file.filePath === this.$selectedFilePath());
    return selected ?? files[0];
  });

  protected readonly $sideEffects: Signal<TurnSideEffect[]> = computed(
    () => this.data.$preview()?.notCovered ?? []
  );

  protected readonly $revertDisabled: Signal<boolean> = computed(
    () => this.data.$isLoading() || !(this.data.$preview()?.revertible ?? false)
  );

  protected readonly $revertLabel: Signal<Translatable> = computed(() => {
    const count = this.$coveredTurnIds().length;
    if (count === 1) {
      return new TranslationKey("AI.CHANGES.REVERT_COUNT_ONE");
    }
    return count > 1
      ? new TranslationKey("AI.CHANGES.REVERT_COUNT", { count })
      : new TranslationKey("AI.CHANGES.REVERT");
  });

  constructor() {
    const dialogController = inject<DefaultDialogController<void>>(DefaultDialogController);

    dialogController.init(
      new DefaultDialogControllerConfigBuilder()
        .withTitle(new TranslationKey("AI.CHANGES.TITLE"), "mm_reset_changes")
        .isConfirmable(true, { confirmText: new TranslationKey("AI.CHANGES.CONFIRM") })
        .isCancelable(false)
        .isConfirmOnEnter(false)
        .withDataCy("ai-changes-dialog")
        .build()
    );
  }

  protected onAnchorSelected(turn: ChangeTurn): void {
    this.data.selectAnchor(turn.id);
  }

  protected selectFile(filePath: string): void {
    this.$selectedFilePath.set(filePath);
  }

  protected fileTabLabel(filePath: string): string {
    const baseName = filePath.split("/").pop() ?? filePath;
    return baseName.replace(RULETREE_FILE_SUFFIX, "");
  }

  protected onRevert(): void {
    const anchorTurnId = this.data.$preview()?.anchorTurnId;
    if (isDefined(anchorTurnId)) {
      this.data.revert(anchorTurnId);
    }
  }
}
