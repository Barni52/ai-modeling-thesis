import { inject, Injectable, Signal, signal } from "@angular/core";
import { takeUntilDestroyed } from "@angular/core/rxjs-interop";
import { AppAuthService } from "@mm/core/auth/app-auth.service";
import { WINDOW_REF } from "@mm/core/browser/util/window-injectable";
import { LoggingService } from "@mm/core/logging/logging.service";
import { AiApiService } from "@mm/features/ai/services/ai-api.service";
import { AiSseService } from "@mm/features/ai/services/ai-sse.service";
import { AiWorkspaceContextService } from "@mm/features/ai/services/ai-workspace-context.service";
import { ChatStore } from "@mm/features/ai/store/chat.store";
import { isDefined } from "@mm/shared/utils/is-defined";
import {
  auditTime,
  catchError,
  distinctUntilChanged,
  filter,
  fromEvent,
  merge,
  Observable,
  of,
  switchMap,
  take,
  tap,
  timeout,
} from "rxjs";

const FOCUS_SYNC_DEBOUNCE_MS = 500;
const USER_ID_TIMEOUT_MS = 2000;

/**
 * Owns everything that keeps the AI backend in step with the current workspace: the SSE
 * channel, the periodic sync, the auth token refresh and the initial conversation load.
 */
@Injectable({
  providedIn: "root",
})
export class AiSessionService {
  private readonly aiApiService = inject(AiApiService);
  private readonly aiSseService = inject(AiSseService);
  private readonly appAuthService = inject(AppAuthService);
  private readonly chatStore = inject(ChatStore);
  private readonly logging = inject(LoggingService);
  private readonly windowRef = inject<Window>(WINDOW_REF);
  private readonly workspaceContext = inject(AiWorkspaceContextService);

  private readonly $mcpUrlState = signal<string>("");
  private readonly $connectedWorkspaceId = signal<string | null>(null);

  readonly $mcpUrl: Signal<string> = this.$mcpUrlState.asReadonly();

  constructor() {
    this.streamWorkspaceConnection()
      .pipe(takeUntilDestroyed())
      .subscribe((mcpUrl) => this.$mcpUrlState.set(mcpUrl ?? ""));

    this.streamFocusTriggeredSync()
      .pipe(takeUntilDestroyed())
      .subscribe((mcpUrl) => this.$mcpUrlState.set(mcpUrl));
  }

  streamLlmActive(): Observable<boolean> {
    return this.aiApiService.llmActive().pipe(
      catchError((error) => {
        this.logging.logError({ message: "Failed to query AI availability", cause: error });
        return of(false);
      })
    );
  }

  streamSync(): Observable<string> {
    const token = this.workspaceContext.getAuthorizationHeaderValue();
    return this.workspaceContext.streamForCurrentWorkspace((workspaceId) =>
      this.streamUserIdOrEmpty().pipe(
        switchMap((userId) => this.aiApiService.sync(token, workspaceId, userId))
      )
    );
  }

  refreshMarkers(): void {
    const token = this.workspaceContext.getAuthorizationHeaderValue();
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) => this.chatStore.loadAiMarkers(workspaceId, token))
      .subscribe();
  }

  private streamWorkspaceConnection(): Observable<string | null> {
    return this.workspaceContext.streamWorkspaceIdChanges().pipe(
      distinctUntilChanged(),
      switchMap((workspaceId) =>
        isDefined(workspaceId)
          ? this.streamActivateWorkspace(workspaceId)
          : this.streamDeactivateWorkspace()
      )
    );
  }

  private streamDeactivateWorkspace(): Observable<null> {
    this.aiSseService.disconnect();
    return of(null);
  }

  private streamActivateWorkspace(workspaceId: string): Observable<string | null> {
    return this.streamLlmActive().pipe(
      filter((active) => active),
      tap(() => this.connectWorkspace(workspaceId)),
      switchMap(() => this.streamSyncOrEmpty()),
      tap(() => {
        this.refreshMarkers();
        this.loadConversation();
      })
    );
  }

  private loadConversation(): void {
    const token = this.workspaceContext.getAuthorizationHeaderValue();
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) =>
        merge(
          this.chatStore.loadHistory(workspaceId, token),
          this.chatStore.loadPlanDoc(workspaceId, token)
        )
      )
      .subscribe();
  }

  private connectWorkspace(workspaceId: string): void {
    if (workspaceId !== this.$connectedWorkspaceId()) {
      this.chatStore.resetWorkspaceState();
      this.$connectedWorkspaceId.set(workspaceId);
    }
    this.aiSseService.connect(workspaceId);
    this.aiSseService.setRefreshHandler(() => this.refreshAuthToken());
    this.aiSseService.setMarkersRefreshHandler(() => this.refreshMarkers());
  }

  private streamFocusTriggeredSync(): Observable<string> {
    return merge(
      fromEvent(this.windowRef, "focus"),
      fromEvent(this.windowRef.document, "visibilitychange")
    ).pipe(
      filter(() => this.isVisibleAndConnected()),
      auditTime(FOCUS_SYNC_DEBOUNCE_MS),
      switchMap(() => this.streamSyncOrEmpty())
    );
  }

  private isVisibleAndConnected(): boolean {
    return (
      this.windowRef.document.visibilityState === "visible" &&
      isDefined(this.$connectedWorkspaceId())
    );
  }

  private streamSyncOrEmpty(): Observable<string> {
    return this.streamSync().pipe(
      catchError((error) => {
        this.logging.logError({ message: "Failed to sync the AI session", cause: error });
        return of("");
      })
    );
  }

  private refreshAuthToken(): void {
    const token = this.workspaceContext.getAuthorizationHeaderValue();
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) =>
        this.aiApiService.refreshToken(workspaceId, token)
      )
      .pipe(
        catchError((error) => {
          this.logging.logError({ message: "AI token refresh failed", cause: error });
          return of(undefined);
        })
      )
      .subscribe();
  }

  private streamUserIdOrEmpty(): Observable<string> {
    return this.appAuthService.getUserId().pipe(
      take(1),
      timeout(USER_ID_TIMEOUT_MS),
      catchError(() => of(""))
    );
  }
}
