import { Injectable } from "@angular/core";
import { FunctionProperties } from "@merlin-ng-libs/sdk/util";
import {
  TestingRuleDragService,
  TestingRuleDragServiceDropZoneRegistration,
} from "@mm/features/editors/ruletree-editors/shared/ruletree-integration-testing/testing-rule-drag.service";
import { RuleDragEvent, RuleDropEvent } from "@mm/features/rule-drag-drop/rule-drag.model";
import { EMPTY, Observable } from "rxjs";

@Injectable()
export class ReadOnlyTestingRuleDragService implements FunctionProperties<TestingRuleDragService> {
  readonly drop$: Observable<RuleDropEvent> = EMPTY;
  readonly activeDrag$: Observable<RuleDragEvent> = EMPTY;
  readonly dropZones = new TestingRuleDragServiceDropZoneRegistration();

  dragCurrentSelectionToNode(): void {
    return;
  }

  dragNewOperatorToNode(): void {
    return;
  }

  dragFeatureStructureElementToNode(): void {
    return;
  }

  dragToNode(): void {
    return;
  }

  dragCurrentSelectionBetweenRules(): void {
    return;
  }

  dragNewOperatorBetweenRules(): void {
    return;
  }

  dragFeatureStructureElementBetweenRules(): void {
    return;
  }

  dragBetweenRules(): void {
    return;
  }

  dragCurrentSelectionToEndOfRuleSheet(): void {
    return;
  }

  dragNewOperatorToEndOfRuleSheet(): void {
    return;
  }

  dragFeatureStructureElementToEndOfRuleSheet(): void {
    return;
  }

  dragToEndOfRuleSheet(): void {
    return;
  }

  drop(): void {
    return;
  }
}
