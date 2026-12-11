import { Injectable } from "@angular/core";
import { FunctionProperties } from "@merlin-ng-libs/sdk/util";
import { RuleDragFacadeService } from "@mm/features/rule-drag-drop/rule-drag-facade.service";
import {
  RuleDragEvent,
  RuleDraggable,
  RuleDropEvent,
} from "@mm/features/rule-drag-drop/rule-drag.model";
import { EMPTY, Observable, of } from "rxjs";

@Injectable()
export class ReadOnlyRuleDragFacadeService implements FunctionProperties<RuleDragFacadeService> {
  streamCurrentDraggable(): Observable<RuleDraggable | undefined> {
    return of(undefined);
  }

  streamCurrentlyDraggedNodeIds(): Observable<string[]> {
    return of([]);
  }

  streamIsDragInProgress(): Observable<boolean> {
    return of(false);
  }

  streamActiveDragEvents(): Observable<RuleDragEvent | undefined> {
    return of(undefined);
  }

  streamDropEvents(): Observable<RuleDropEvent> {
    return EMPTY;
  }
}
