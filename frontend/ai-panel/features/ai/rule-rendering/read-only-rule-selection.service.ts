import { Injectable } from "@angular/core";
import { FunctionProperties } from "@merlin-ng-libs/sdk/util";
import { RuleSelectionService } from "@mm/features/rule-selection/rule-selection.service";
import { StructuredRuleSelection } from "@mm/features/rule-selection/structured-rule-selection.type";
import { Observable, of } from "rxjs";

const EMPTY_SELECTION: StructuredRuleSelection = {
  selectedNodesPerRule: {},
  selectedStructuresPerRule: {},
};

@Injectable()
export class ReadOnlyRuleSelectionService implements FunctionProperties<RuleSelectionService> {
  streamStructuredSelection(): Observable<StructuredRuleSelection> {
    return of(EMPTY_SELECTION);
  }

  streamRuleIdsWithSelectedNodes(): Observable<string[]> {
    return of([]);
  }

  getCurrentStructuredSelection(): StructuredRuleSelection {
    return EMPTY_SELECTION;
  }

  streamIsSelected(): Observable<boolean> {
    return of(false);
  }

  clearSelection(): void {
    return;
  }

  replaceSelection(): void {
    return;
  }

  toggleSelection(): void {
    return;
  }

  replaceTemporarySelection(): void {
    return;
  }

  applyTemporarySelection(): void {
    return;
  }

  handleRuleNodeClickEvent(): void {
    return;
  }
}
