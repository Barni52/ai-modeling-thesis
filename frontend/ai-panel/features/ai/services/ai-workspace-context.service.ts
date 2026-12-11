import { inject, Injectable } from "@angular/core";
import { AuthService } from "@merlin-ng-libs/sdk-experimental/auth";
import { WorkspaceSelectors } from "@mm/core/state/workspace/workspace.selectors";
import { isDefined } from "@mm/shared/utils/is-defined";
import { Store } from "@ngrx/store";
import { filter, Observable, switchMap, take } from "rxjs";

const AUTHORIZATION_HEADER = "Authorization";

@Injectable({
  providedIn: "root",
})
export class AiWorkspaceContextService {
  private readonly authService = inject(AuthService);
  private readonly store = inject(Store);

  /** Emits `undefined` while no workspace is connected, so callers can tear down on disconnect. */
  streamWorkspaceIdChanges(): Observable<string | undefined> {
    return this.store.select(WorkspaceSelectors.connectedId);
  }

  streamConnectedWorkspaceId(): Observable<string> {
    return this.streamWorkspaceIdChanges().pipe(filter(isDefined));
  }

  /**
   * Resolves the currently connected workspace once and feeds it into the given operation.
   * Every AI command needs the workspace id, so this keeps the take(1) + switchMap plumbing
   * in a single place instead of repeating it per command.
   */
  streamForCurrentWorkspace<T>(operation: (workspaceId: string) => Observable<T>): Observable<T> {
    return this.streamConnectedWorkspaceId().pipe(take(1), switchMap(operation));
  }

  getAuthorizationHeaderValue(): string {
    return this.authService.getHttpAuthorizationHeader()[AUTHORIZATION_HEADER] ?? "";
  }
}
