import { computed, inject, Injectable, Signal } from "@angular/core";
import { TranslationKey } from "@merlin-ng-libs/sdk/util";
import { FilesStore } from "@mm/core/data-access/files/files.store";
import { ErrorHandlingService } from "@mm/core/error/error-handling.service";
import { AiApiService } from "@mm/features/ai/services/ai-api.service";
import { AiSessionService } from "@mm/features/ai/services/ai-session.service";
import { AiSseService } from "@mm/features/ai/services/ai-sse.service";
import { AiWorkspaceContextService } from "@mm/features/ai/services/ai-workspace-context.service";
import { ChatStore } from "@mm/features/ai/store/chat.store";
import { ModeId } from "@mm/features/ai/types/chat-mode.types";
import { ChatMessage, RestoredDraft } from "@mm/features/ai/types/chat.types";
import { ModelSelection, ProviderCatalogEntry } from "@mm/features/ai/types/llm.types";
import { NotificationErrorToastMessage } from "@mm/features/notification/util/toast-notification.factory";
import { catchError, Observable, of, switchMap } from "rxjs";

/**
 * Component-facing entry point for the chat conversation itself. Session, plan and change
 * tracking concerns live in their own facades.
 */
@Injectable({
  providedIn: "root",
})
export class AiFacadeService {
  private readonly aiApiService = inject(AiApiService);
  private readonly aiSseService = inject(AiSseService);
  private readonly chatStore = inject(ChatStore);
  private readonly errorHandling = inject(ErrorHandlingService);
  private readonly filesStore = inject(FilesStore);
  private readonly session = inject(AiSessionService);
  private readonly workspaceContext = inject(AiWorkspaceContextService);

  readonly $chatMessages: Signal<ChatMessage[]> = this.chatStore.$chatMessages;
  readonly $isResponseLoading: Signal<boolean> = this.chatStore.$isResponseLoading;
  readonly $isStopping: Signal<boolean> = this.chatStore.$isStopping;
  readonly $restoredDraft: Signal<RestoredDraft | null> = this.chatStore.$restoredDraft;
  readonly $modeId: Signal<ModeId> = this.chatStore.$modeId;
  readonly $selection: Signal<ModelSelection | undefined> = this.chatStore.$selection;
  readonly $loadingActivity: Signal<string | null> = this.aiSseService.$activity;

  readonly $streamingContent: Signal<string | null> = computed(
    () => this.chatStore.$streamingMessage()?.content ?? null
  );

  readonly $streamingIsFinal: Signal<boolean> = computed(
    () => this.chatStore.$streamingMessage()?.isFinal ?? false
  );

  submitMessage(messageText: string, files?: File[], selection?: ModelSelection): void {
    this.aiSseService.clearActivity();
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) =>
        this.chatStore.submitMessage(messageText, workspaceId, files, selection)
      )
      .pipe(switchMap(() => this.streamTurnFollowUp()))
      .subscribe();
  }

  stopResponse(): void {
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) => this.chatStore.stopResponse(workspaceId))
      .subscribe();
  }

  clearChat(): void {
    this.aiSseService.clearActivity();
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) => this.chatStore.clearChat(workspaceId))
      .subscribe();
  }

  loadHistory(): void {
    const token = this.workspaceContext.getAuthorizationHeaderValue();
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) => this.chatStore.loadHistory(workspaceId, token))
      .subscribe();
  }

  streamSupportedModels(): Observable<ProviderCatalogEntry[]> {
    return this.aiApiService.getSupportedModels().pipe(
      catchError((error) => {
        this.errorHandling.handleError(
          { message: "Failed to load the supported AI models", cause: error },
          NotificationErrorToastMessage.create(new TranslationKey("AI.ERRORS.MODELS_FAILED")),
          error
        );
        return of([]);
      })
    );
  }

  clearRestoredDraft(): void {
    this.chatStore.clearRestoredDraft();
  }

  setModeId(modeId: ModeId): void {
    this.chatStore.setModeId(modeId);
  }

  setSelection(selection: ModelSelection): void {
    this.chatStore.setSelection(selection);
  }

  /**
   * A finished turn may have touched workspace files, produced new change markers and rewritten
   * the plan, so all three have to be pulled again before the UI can be trusted.
   */
  private streamTurnFollowUp(): Observable<unknown> {
    this.filesStore.signalFetchWorkspaceElements();
    this.session.refreshMarkers();
    const token = this.workspaceContext.getAuthorizationHeaderValue();
    return this.workspaceContext.streamForCurrentWorkspace((workspaceId) =>
      this.chatStore.loadPlanDoc(workspaceId, token)
    );
  }
}
