import { Injectable } from "@angular/core";
import { FunctionProperties } from "@merlin-ng-libs/sdk/util";
import { RuletreeTestingService } from "@mm/features/editors/ruletree-editors/shared/ruletree-integration-testing/ruletree-testing.service";

@Injectable()
export class ReadOnlyRuletreeTestingService
  implements Omit<FunctionProperties<RuletreeTestingService>, "ngOnDestroy">
{
  dragFeatureStructureElementToNode(): void {
    return;
  }

  dragFeatureStructureElementBetweenRules(): void {
    return;
  }
}
