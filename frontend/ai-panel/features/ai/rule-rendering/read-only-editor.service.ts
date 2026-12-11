import { Injectable } from "@angular/core";
import { FunctionProperties, Translatable } from "@merlin-ng-libs/sdk/util";
import { ReadonlyEditorService } from "@mm/core/editor/readonly/readonly-editor.service";
import { Observable, of } from "rxjs";

@Injectable()
export class ReadOnlyEditorService implements FunctionProperties<ReadonlyEditorService> {
  streamIsReadonly(): Observable<boolean> {
    return of(true);
  }

  isReadonly(): boolean {
    return true;
  }

  streamCanLock(): Observable<boolean> {
    return of(false);
  }

  streamCanUnlock(): Observable<boolean> {
    return of(false);
  }

  streamCanForceUnlock(): Observable<boolean> {
    return of(false);
  }

  lock(): void {
    return;
  }

  forceUnlock(): void {
    return;
  }

  getLocalizedMessages(): Observable<Translatable> {
    return of("");
  }
}
