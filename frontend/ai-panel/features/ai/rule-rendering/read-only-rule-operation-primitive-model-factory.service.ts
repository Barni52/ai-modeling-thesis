import { Injectable } from "@angular/core";
import { FunctionProperties } from "@merlin-ng-libs/sdk/util";
import { RuleOperationPrimitiveModelFactoryService } from "@mm/features/rule-drag-drop/rule-operations/primitive-model-factory/rule-operation-primitive-model-factory.service";
import { RuleOperationPrimitiveModelFactoryResult } from "@mm/features/rule-drag-drop/rule-operations/primitive-model-factory/rule-operation-primitive-model-factory.types";
import { EMPTY, Observable } from "rxjs";

@Injectable()
export class ReadOnlyRuleOperationPrimitiveModelFactoryService
  implements FunctionProperties<RuleOperationPrimitiveModelFactoryService>
{
  forDraggableDuringDrag(): Observable<RuleOperationPrimitiveModelFactoryResult> {
    return EMPTY;
  }

  forDraggableDuringDrop(): Observable<RuleOperationPrimitiveModelFactoryResult | undefined> {
    return EMPTY;
  }
}
