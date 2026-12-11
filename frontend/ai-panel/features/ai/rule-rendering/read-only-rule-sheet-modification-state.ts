import { Injectable } from "@angular/core";
import { FunctionProperties } from "@merlin-ng-libs/sdk/util";
import { RuleSheetModificationState } from "@mm/features/rule-drag-drop/rule-operations/rule-sheet-modification-state";

@Injectable()
export class ReadOnlyRuleSheetModificationState
  implements FunctionProperties<RuleSheetModificationState>
{
  setNoOperation(): void {
    return;
  }

  setCurrentModification(): void {
    return;
  }

  isCurrentModificationStateValid(): boolean {
    return true;
  }

  applyCurrentModificationStateIfValid(): boolean {
    return false;
  }

  applyCurrentModificationStateWithoutValidation(): boolean {
    return false;
  }

  executeOperation(): void {
    return;
  }

  ngOnDestroy(): void {
    return;
  }
}
