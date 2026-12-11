import { Injectable } from "@angular/core";
import { FunctionProperties } from "@merlin-ng-libs/sdk/util";
import { RuletreeReferenceNavigationService } from "@mm/features/rule-renderer/rule-primitives/conditional-state-ruletree-reference-primitive/ruletree-reference-navigation.service";

@Injectable()
export class ReadOnlyRuletreeReferenceNavigationService
  implements FunctionProperties<RuletreeReferenceNavigationService>
{
  canOpen(): boolean {
    return false;
  }

  openRuletree(): void {
    return;
  }
}
