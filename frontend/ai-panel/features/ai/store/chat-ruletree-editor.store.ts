import { inject, Injectable, Provider, signal, Signal } from "@angular/core";
import {
  $RULETREE_ID,
  RULETREE_ID$,
} from "@mm/features/editors/ruletree-editors/shared/types/ruletree-editor-id";
import {
  RULETREE_EDITOR_STORE,
  RuletreeEditorStore,
  RuletreeTab,
} from "@mm/features/editors/ruletree-editors/shared/types/ruletree-editor-store";
import {
  RuleModel,
  RuleSheetGroup,
} from "@mm/features/editors/ruletree-editors/shared/types/ruletree-model";
import { RuleSheetQuery } from "@mm/features/rule-renderer/util/rule-sheet-query";
import { isDefined } from "@mm/shared/utils/is-defined";
import { filter, Observable, of } from "rxjs";

const CHAT_RULETREE_ID = "chat-rule-view";

/**
 * Stand-in editor store for rules rendered inside the chat: there is no tab, no sheet and
 * nothing to persist, so every query answers with the empty equivalent.
 */
@Injectable()
export class ChatRuletreeEditorStore implements RuletreeEditorStore {
  private readonly $ruletreeId: Signal<string | undefined> =
    signal<string | undefined>(CHAT_RULETREE_ID);

  streamCurrentTabId(): Observable<string | undefined> {
    return of(undefined);
  }

  streamCurrentRuletreeId(): Observable<string | undefined> {
    return of(CHAT_RULETREE_ID);
  }

  getCurrentRuletreeId(): Signal<string | undefined> {
    return this.$ruletreeId;
  }

  streamTabs(): Observable<RuletreeTab[] | undefined> {
    return of([]);
  }

  setCurrentTab(): void {
    return;
  }

  addTab(): void {
    return;
  }

  deleteTab(): void {
    return;
  }

  moveTab(): void {
    return;
  }

  getCachedRulesForTab(): RuleModel[] | undefined {
    return undefined;
  }

  streamRulesForCurrentTab(): Observable<RuleModel[]> {
    return of([]);
  }

  streamResolvedRulesForCurrentTab(): Observable<RuleModel[]> {
    return of([]);
  }

  streamRulesAndGroupsForCurrentTab(): Observable<{
    rules: RuleModel[];
    groups: RuleSheetGroup[];
  }> {
    return of({ rules: [], groups: [] });
  }

  streamRuleOnCurrentTab(): Observable<RuleModel | undefined> {
    return of(undefined);
  }

  streamResolvedRuleOnCurrentTab(): Observable<RuleModel | undefined> {
    return of(undefined);
  }

  setRulesOnCurrentTab(): void {
    return;
  }

  streamGroupsOnCurrentTab(): Observable<RuleSheetGroup[]> {
    return of([]);
  }

  streamRuleSheetQueryForCurrentTab(): Observable<RuleSheetQuery> {
    return of(new RuleSheetQuery([], []));
  }
  renameTab(tabId: string, newName: string): void {
    return;
  }
}

export const CHAT_RULETREE_EDITOR_STORE_PROVIDERS: Provider[] = [
  ChatRuletreeEditorStore,
  { provide: RULETREE_EDITOR_STORE, useExisting: ChatRuletreeEditorStore },
  {
    provide: RULETREE_ID$,
    useFactory: () =>
      inject(RULETREE_EDITOR_STORE).streamCurrentRuletreeId().pipe(filter(isDefined)),
  },
  {
    provide: $RULETREE_ID,
    useFactory: () => inject(RULETREE_EDITOR_STORE).getCurrentRuletreeId(),
  },
];
