import { computed, inject, Injectable, Signal, signal } from "@angular/core";
import { TranslationKey } from "@merlin-ng-libs/sdk/util";
import { AiChangesStore } from "@mm/core/data-access/ai-changes/ai-changes.store";
import { AiChangeMarkerFiles } from "@mm/core/data-access/ai-changes/ai-changes.types";
import { ErrorHandlingService } from "@mm/core/error/error-handling.service";
import { LoggingService } from "@mm/core/logging/logging.service";
import { AiApiService } from "@mm/features/ai/services/ai-api.service";
import { AiPreferencesStorageService } from "@mm/features/ai/services/ai-preferences-storage.service";
import { ChatState, INITIAL_CHAT_STATE } from "@mm/features/ai/store/chat.state";
import {
  AiChangeMarkersResponse,
  ChangesPreview,
  ChangeTurn,
  RevertResult,
} from "@mm/features/ai/types/ai-changes.types";
import { ModeId } from "@mm/features/ai/types/chat-mode.types";
import { ChatMessage, RestoredDraft, StreamingMessage } from "@mm/features/ai/types/chat.types";
import { ModelSelection } from "@mm/features/ai/types/llm.types";
import { ParsedPlan, PlanDocument, PlanStage, TodoItem } from "@mm/features/ai/types/plan.types";
import { parsePlanMarkdown } from "@mm/features/ai/util/plan-markdown.util";
import { NotificationErrorToastMessage } from "@mm/features/notification/util/toast-notification.factory";
import { isDefined } from "@mm/shared/utils/is-defined";
import { catchError, map, Observable, of, switchMap, tap } from "rxjs";

@Injectable({ providedIn: "root" })
export class ChatStore {
  private readonly aiApiService = inject(AiApiService);
  private readonly aiChangesStore = inject(AiChangesStore);
  private readonly errorHandling = inject(ErrorHandlingService);
  private readonly logging = inject(LoggingService);
  private readonly preferencesStorage = inject(AiPreferencesStorageService);

  private readonly $state = signal<ChatState>(INITIAL_CHAT_STATE);

  readonly $chatMessages: Signal<ChatMessage[]> = computed(() => this.$state().chatMessages);
  readonly $isResponseLoading: Signal<boolean> = computed(() => this.$state().isResponseLoading);
  readonly $isStopping: Signal<boolean> = computed(() => this.$state().isStopping);
  readonly $streamingMessage: Signal<StreamingMessage | null> = computed(
    () => this.$state().streamingMessage
  );
  readonly $modeId: Signal<ModeId> = computed(() => this.$state().modeId);
  readonly $selection: Signal<ModelSelection | undefined> = computed(() => this.$state().selection);
  readonly $restoredDraft: Signal<RestoredDraft | null> = computed(
    () => this.$state().restoredDraft
  );
  readonly $planDoc: Signal<string | null> = computed(() => this.$state().planDoc);
  readonly $todos: Signal<TodoItem[]> = computed(() => this.$state().todos);
  readonly $parsedPlan: Signal<ParsedPlan | null> = computed(() =>
    parsePlanMarkdown(this.$state().planDoc)
  );
  readonly $planStage: Signal<PlanStage> = computed(() => {
    const { planDoc, todos, isPlanRunning } = this.$state();
    if (todos.length > 0) {
      return todos.every((todo) => todo.status === "done") ? "complete" : "executing";
    }
    if (isPlanRunning) {
      return "executing";
    }
    return planDoc !== null ? "ready" : "none";
  });
  readonly $changeTurns: Signal<ChangeTurn[]> = computed(() => this.$state().changeTurns);
  readonly $changesPreview: Signal<ChangesPreview | null> = computed(
    () => this.$state().changesPreview
  );
  readonly $isChangesLoading: Signal<boolean> = computed(() => this.$state().isChangesLoading);

  constructor() {
    this.restorePreferences();
  }

  appendStreamingDelta(messageId: string, text: string): void {
    if (this.$isStopping() || !this.$isResponseLoading()) {
      return;
    }
    this.patchWith((state) => {
      const current = state.streamingMessage;
      if (!current || current.messageId !== messageId) {
        return { streamingMessage: { messageId, content: text, isFinal: false } };
      }
      return {
        streamingMessage: {
          messageId,
          content: current.content + text,
          isFinal: current.isFinal,
        },
      };
    });
  }

  markStreamAsFinal(messageId: string): void {
    if (this.$isStopping() || !this.$isResponseLoading()) {
      return;
    }
    this.patchWith((state) => {
      const current = state.streamingMessage;
      if (!current || current.messageId !== messageId) {
        return { streamingMessage: { messageId, content: "", isFinal: true } };
      }
      return { streamingMessage: { ...current, isFinal: true } };
    });
  }

  clearStreamingMessage(): void {
    this.patch({ streamingMessage: null });
  }

  clearRestoredDraft(): void {
    this.patch({ restoredDraft: null });
  }

  loadHistory(workspaceId: string, token: string): Observable<ChatMessage[] | undefined> {
    return this.aiApiService.getHistory(workspaceId, token).pipe(
      tap((history: ChatMessage[]) =>
        this.patch({ chatMessages: (history ?? []).filter(isDefined) })
      ),
      catchError((error) => {
        this.errorHandling.handleError(
          { message: "Failed to load the AI chat history", cause: error },
          NotificationErrorToastMessage.create(new TranslationKey("AI.ERRORS.HISTORY_FAILED")),
          error
        );
        return of(undefined);
      })
    );
  }

  clearChat(workspaceId: string): Observable<void | undefined> {
    this.patch({
      chatMessages: [],
      isResponseLoading: false,
      streamingMessage: null,
    });
    return this.aiApiService.clearHistory(workspaceId).pipe(
      catchError((error) => {
        this.errorHandling.handleError(
          { message: "Failed to clear the AI chat history", cause: error },
          NotificationErrorToastMessage.create(new TranslationKey("AI.ERRORS.CLEAR_FAILED")),
          error
        );
        return of(undefined);
      })
    );
  }

  submitMessage(
    messageText: string,
    workspaceId: string,
    files?: File[],
    selection?: ModelSelection
  ): Observable<ChatMessage | undefined> {
    const outgoing: ChatMessage = {
      content: messageText,
      time: Date.now(),
      senderType: "user",
      fileNames: files?.map((file) => file.name),
    };

    this.patchWith((state) => ({
      chatMessages: [...state.chatMessages, outgoing],
      isResponseLoading: true,
      isStopping: false,
      streamingMessage: null,
    }));

    return this.aiApiService
      .sendMessage(workspaceId, outgoing, files, selection, this.$modeId())
      .pipe(
        tap((response: ChatMessage | undefined) => {
          if (!isDefined(response)) {
            this.errorHandling.handleError(
              { message: "The AI returned an empty response", cause: undefined },
              NotificationErrorToastMessage.create(new TranslationKey("AI.ERRORS.SEND_FAILED")),
              undefined
            );
            this.restoreDraft(messageText, files);
            return;
          }
          if (response.rolledBack) {
            this.restoreDraft(messageText, files);
            return;
          }
          this.appendResponse(response);
        }),
        switchMap((response: ChatMessage | undefined) =>
          this.streamPlanRunOutcome(workspaceId, response).pipe(map(() => response))
        ),
        catchError((error) => {
          this.errorHandling.handleError(
            { message: "Failed to send the AI chat message", cause: error },
            NotificationErrorToastMessage.create(new TranslationKey("AI.ERRORS.SEND_FAILED")),
            error
          );
          this.restoreDraft(messageText, files);
          this.patch({ isPlanRunning: false, todos: [] });
          return of(undefined);
        })
      );
  }

  stopResponse(workspaceId: string): Observable<void | undefined> {
    this.patch({ isStopping: true, streamingMessage: null });
    return this.aiApiService.stopResponse(workspaceId).pipe(
      catchError((error) => {
        this.patch({ isStopping: false });
        this.errorHandling.handleError(
          { message: "Failed to stop the running AI response", cause: error },
          NotificationErrorToastMessage.create(new TranslationKey("AI.ERRORS.STOP_FAILED")),
          error
        );
        return of(undefined);
      })
    );
  }

  setModeId(modeId: ModeId): void {
    this.patch({ modeId });
    this.preferencesStorage.write({ modeId, selection: this.$selection() });
  }

  setSelection(selection: ModelSelection): void {
    this.patch({ selection });
    this.preferencesStorage.write({ modeId: this.$modeId(), selection });
  }

  loadChangeTurns(workspaceId: string, token: string): Observable<ChangeTurn[] | undefined> {
    return this.aiApiService.getChanges(workspaceId, token).pipe(
      tap((turns: ChangeTurn[]) => this.patch({ changeTurns: turns ?? [] })),
      catchError((error) => {
        this.errorHandling.handleError(
          { message: "Failed to load the AI change turns", cause: error },
          NotificationErrorToastMessage.create(new TranslationKey("AI.ERRORS.CHANGES_LOAD_FAILED")),
          error
        );
        return of(undefined);
      })
    );
  }

  loadChangesPreview(
    workspaceId: string,
    anchorTurnId: string,
    token: string
  ): Observable<ChangesPreview | undefined> {
    this.patch({ isChangesLoading: true });
    return this.aiApiService.getChangesPreview(workspaceId, anchorTurnId, token).pipe(
      tap((preview: ChangesPreview) =>
        this.patch({ changesPreview: preview ?? null, isChangesLoading: false })
      ),
      catchError((error) => {
        this.patch({ isChangesLoading: false });
        this.errorHandling.handleError(
          { message: "Failed to load the AI changes preview", cause: error },
          NotificationErrorToastMessage.create(
            new TranslationKey("AI.ERRORS.CHANGES_PREVIEW_FAILED")
          ),
          error
        );
        return of(undefined);
      })
    );
  }

  acknowledgeChanges(workspaceId: string, upToTurnId: string): Observable<void | undefined> {
    return this.aiApiService.acknowledgeChanges(workspaceId, upToTurnId).pipe(
      tap(() =>
        this.patchWith((state) => ({
          changeTurns: state.changeTurns.map((turn) => ({ ...turn, acknowledged: true })),
        }))
      ),
      catchError((error) => {
        this.errorHandling.handleError(
          { message: "Failed to acknowledge the AI changes", cause: error },
          NotificationErrorToastMessage.create(
            new TranslationKey("AI.ERRORS.CHANGES_ACKNOWLEDGE_FAILED")
          ),
          error
        );
        return of(undefined);
      })
    );
  }

  revertChanges(workspaceId: string, anchorTurnId: string): Observable<RevertResult> {
    return this.aiApiService.revertChanges(workspaceId, anchorTurnId).pipe(
      tap((result: RevertResult) =>
        this.patch({
          changeTurns: result?.turns ?? [],
          changesPreview: null,
        })
      )
    );
  }

  clearChangesPreview(): void {
    this.patch({ changesPreview: null, isChangesLoading: false });
  }

  loadAiMarkers(
    workspaceId: string,
    token: string
  ): Observable<AiChangeMarkersResponse | undefined> {
    return this.aiApiService.getChangeMarkers(workspaceId, token).pipe(
      tap((response: AiChangeMarkersResponse) => this.applyMarkers(response)),
      catchError((error) => {
        this.logging.logError({
          message: "Failed to refresh the AI change markers",
          cause: error,
        });
        return of(undefined);
      })
    );
  }

  /**
   * A plan rewritten between runs supersedes the previous checklist, but one written while a run
   * is in flight must keep it — otherwise the strip drops back to "ready" mid-execution.
   */
  setPlanDoc(markdown: string): void {
    const hasContent = markdown.trim().length > 0;
    this.patchWith((state) => ({
      planDoc: hasContent ? markdown : null,
      todos: state.isPlanRunning ? state.todos : [],
    }));
  }

  startPlanRun(): void {
    this.patch({ isPlanRunning: true });
  }

  loadPlanDoc(workspaceId: string, token: string): Observable<PlanDocument | undefined> {
    return this.aiApiService.getPlan(workspaceId, token).pipe(
      tap((plan: PlanDocument | undefined) => {
        const hasContent = isDefined(plan) && plan.markdown.trim().length > 0;
        this.patch({ planDoc: hasContent ? plan.markdown : null });
      }),
      catchError((error) => {
        this.logging.logError({ message: "Failed to load the AI plan", cause: error });
        return of(undefined);
      })
    );
  }

  clearPlanDoc(workspaceId: string): Observable<void | undefined> {
    return this.aiApiService.clearPlan(workspaceId).pipe(
      tap(() => this.patch({ planDoc: null, todos: [] })),
      catchError((error) => {
        this.errorHandling.handleError(
          { message: "Failed to clear the AI plan", cause: error },
          NotificationErrorToastMessage.create(new TranslationKey("AI.ERRORS.PLAN_CLEAR_FAILED")),
          error
        );
        return of(undefined);
      })
    );
  }

  setTodos(todos: TodoItem[]): void {
    this.patch({ todos: todos ?? [] });
  }

  clearTodos(): void {
    this.patch({ todos: [] });
  }

  resetWorkspaceState(): void {
    this.patch({
      chatMessages: [],
      isResponseLoading: false,
      isStopping: false,
      streamingMessage: null,
      restoredDraft: null,
      planDoc: null,
      todos: [],
      isPlanRunning: false,
      changeTurns: [],
      changesPreview: null,
      isChangesLoading: false,
    });
    this.aiChangesStore.clearMarkers();
  }

  /**
   * A plan is spent once the turn that executed it comes back, so it gets deleted and the strip
   * disappears. The checklist is dropped either way: a run that was stopped, rolled back or gave
   * up half way leaves the plan in place, so it can simply be executed again.
   */
  private streamPlanRunOutcome(
    workspaceId: string,
    response: ChatMessage | undefined
  ): Observable<unknown> {
    const { isPlanRunning, todos } = this.$state();
    if (!isPlanRunning) {
      return of(undefined);
    }
    const answered = isDefined(response) && !response.rolledBack;
    const stoppedPartWayThrough = todos.length > 0 && todos.some((todo) => todo.status !== "done");
    this.patch({ isPlanRunning: false, todos: [] });
    return answered && !stoppedPartWayThrough ? this.clearPlanDoc(workspaceId) : of(undefined);
  }

  private appendResponse(response: ChatMessage): void {
    const incoming: ChatMessage = { ...response, time: Date.now() };
    const hasContent = incoming.content.trim().length > 0;
    this.patchWith((state) => ({
      chatMessages: hasContent ? [...state.chatMessages, incoming] : state.chatMessages,
      isResponseLoading: false,
      isStopping: false,
      streamingMessage: null,
    }));
  }

  /**
   * Takes the optimistically appended message back out of the transcript and hands its text and
   * attachments to the composer, so a turn that never produced an answer can simply be retried.
   */
  private restoreDraft(messageText: string, files: File[] | undefined): void {
    this.patchWith((state) => ({
      chatMessages: state.chatMessages.slice(0, -1),
      isResponseLoading: false,
      isStopping: false,
      streamingMessage: null,
      restoredDraft: { text: messageText, files: files ?? [] },
    }));
  }

  private applyMarkers(response: AiChangeMarkersResponse): void {
    const markers: AiChangeMarkerFiles = {};
    for (const file of response?.files ?? []) {
      markers[file.filePath] = {
        elementIds: file.elementIds ?? [],
        ruleIds: file.ruleIds ?? [],
      };
    }
    this.aiChangesStore.setMarkers(markers);
  }

  private restorePreferences(): void {
    const persisted = this.preferencesStorage.load();
    if (isDefined(persisted.modeId) || isDefined(persisted.selection)) {
      this.patch(persisted);
    }
  }

  private patch(partial: Partial<ChatState>): void {
    this.$state.update((state) => ({ ...state, ...partial }));
  }

  private patchWith(updater: (state: ChatState) => Partial<ChatState>): void {
    this.$state.update((state) => ({ ...state, ...updater(state) }));
  }
}
