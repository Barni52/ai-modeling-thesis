import { inject, Injectable, Signal } from "@angular/core";
import { TranslationKey } from "@merlin-ng-libs/sdk/util";
import { AiChangesStore } from "@mm/core/data-access/ai-changes/ai-changes.store";
import { FilesStore } from "@mm/core/data-access/files/files.store";
import { ErrorHandlingService } from "@mm/core/error/error-handling.service";
import { LogMessage } from "@mm/core/logging/log-message";
import { AiChangesDialogService } from "@mm/features/ai/services/ai-changes-dialog.service";
import { AiFacadeService } from "@mm/features/ai/services/ai-facade.service";
import { AiSessionService } from "@mm/features/ai/services/ai-session.service";
import { AiWorkspaceContextService } from "@mm/features/ai/services/ai-workspace-context.service";
import { ChatStore } from "@mm/features/ai/store/chat.store";
import { ChangesPreview, ChangeTurn, RevertResult } from "@mm/features/ai/types/ai-changes.types";
import { NotificationErrorDialogMessage } from "@mm/features/notification/util/dialog-notification.factory";
import { MessageDialogService } from "@mm/shared/dialog/message-dialog/message-dialog.service";
import { isDefined } from "@mm/shared/utils/is-defined";
import { take, tap } from "rxjs";

interface RevertErrorResponse {
  error?: { reason?: string };
  message?: string;
}

function isRevertErrorResponse(value: unknown): value is RevertErrorResponse {
  return typeof value === "object" && value !== null;
}

@Injectable({
  providedIn: "root",
})
export class AiChangesFacadeService {
  private readonly aiChangesStore = inject(AiChangesStore);
  private readonly changesDialogService = inject(AiChangesDialogService);
  private readonly chatFacade = inject(AiFacadeService);
  private readonly chatStore = inject(ChatStore);
  private readonly errorHandling = inject(ErrorHandlingService);
  private readonly filesStore = inject(FilesStore);
  private readonly messageDialogService = inject(MessageDialogService);
  private readonly session = inject(AiSessionService);
  private readonly workspaceContext = inject(AiWorkspaceContextService);

  readonly $changeTurns: Signal<ChangeTurn[]> = this.chatStore.$changeTurns;
  readonly $changesPreview: Signal<ChangesPreview | null> = this.chatStore.$changesPreview;
  readonly $isChangesLoading: Signal<boolean> = this.chatStore.$isChangesLoading;
  readonly $unreviewedChangeCount: Signal<number> = this.aiChangesStore.$unreviewedChangeCount;

  openChangesDialog(): void {
    this.chatStore.clearChangesPreview();
    this.loadChangeTurns();
    this.changesDialogService
      .openDialog({
        $turns: this.$changeTurns,
        $preview: this.$changesPreview,
        $isLoading: this.$isChangesLoading,
        selectAnchor: (turnId: string) => this.loadChangesPreview(turnId),
        revert: (anchorTurnId: string) => this.confirmRevert(anchorTurnId),
      })
      .pipe(take(1))
      .subscribe((result) => {
        if (result?.type === "CONFIRM") {
          this.acknowledgeChanges();
        }
        this.chatStore.clearChangesPreview();
      });
  }

  loadChangesPreview(anchorTurnId: string): void {
    const token = this.workspaceContext.getAuthorizationHeaderValue();
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) =>
        this.chatStore.loadChangesPreview(workspaceId, anchorTurnId, token)
      )
      .subscribe();
  }

  confirmRevert(anchorTurnId: string): void {
    this.messageDialogService
      .openWarning({
        title: new TranslationKey("AI.CHANGES.REVERT_CONFIRM.TITLE"),
        message: new TranslationKey("AI.CHANGES.REVERT_CONFIRM.MESSAGE", {
          count: this.countManualRows(),
        }),
        confirmButtonI18nKey: new TranslationKey("AI.CHANGES.REVERT_CONFIRM.CONFIRM_BUTTON"),
        cancelButtonI18nKey: new TranslationKey("GENERAL.CANCEL"),
      })
      .pipe(take(1))
      .subscribe((option) => {
        if (option === "CONFIRM") {
          this.executeRevert(anchorTurnId);
        }
      });
  }

  private loadChangeTurns(): void {
    const token = this.workspaceContext.getAuthorizationHeaderValue();
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) =>
        this.chatStore.loadChangeTurns(workspaceId, token)
      )
      .pipe(tap((turns) => this.selectNewestRevertibleTurn(turns)))
      .subscribe();
  }

  private selectNewestRevertibleTurn(turns: ChangeTurn[] | undefined): void {
    const newest = (turns ?? []).find(
      (turn) => turn.status === "tracked" || turn.status === "revert_failed"
    );
    if (isDefined(newest)) {
      this.loadChangesPreview(newest.id);
    }
  }

  private countManualRows(): number {
    const preview = this.$changesPreview();
    let manualCount = 0;
    for (const file of preview?.files ?? []) {
      manualCount += file.structure.filter((row) => row.status === "manual").length;
      manualCount += file.rules.filter((rule) => rule.status === "manual").length;
    }
    return manualCount;
  }

  private executeRevert(anchorTurnId: string): void {
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) =>
        this.chatStore.revertChanges(workspaceId, anchorTurnId)
      )
      .subscribe({
        next: (result: RevertResult) => this.onRevertSettled(result),
        error: (error) => {
          this.showRevertFailure(this.extractRevertFailureReason(error), error);
          this.loadChangeTurns();
        },
      });
  }

  private onRevertSettled(result: RevertResult): void {
    if (result.outcome !== "reverted") {
      this.showRevertFailure(result.failures?.[0]?.error ?? "");
      return;
    }
    this.changesDialogService.closeDialog();
    this.filesStore.signalFetchWorkspaceElements();
    this.chatFacade.loadHistory();
    this.session.refreshMarkers();
  }

  private extractRevertFailureReason(error: unknown): string {
    if (!isRevertErrorResponse(error)) {
      return "";
    }
    return error.error?.reason ?? error.message ?? "";
  }

  private showRevertFailure(reason: string, cause?: LogMessage["cause"]): void {
    this.errorHandling.handleError(
      { message: "Reverting the AI changes failed", cause },
      NotificationErrorDialogMessage.create(
        new TranslationKey("AI.CHANGES.REVERT_FAILED.MESSAGE", { reason })
      ),
      undefined
    );
  }

  private acknowledgeChanges(): void {
    const newest = this.$changeTurns()[0];
    if (!isDefined(newest)) {
      return;
    }
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) =>
        this.chatStore.acknowledgeChanges(workspaceId, newest.id)
      )
      .pipe(tap(() => this.session.refreshMarkers()))
      .subscribe();
  }
}
