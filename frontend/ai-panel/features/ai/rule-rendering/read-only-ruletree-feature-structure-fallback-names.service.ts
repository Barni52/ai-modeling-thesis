import { Injectable } from "@angular/core";
import { FunctionProperties, Index } from "@merlin-ng-libs/sdk/util";
import { RuletreeFeatureStructureFallbackNamesService } from "@mm/features/editors/ruletree-editors/shared/feature-structure/ruletree-feature-structure-fallback-names.service";
import { Observable, of } from "rxjs";

@Injectable()
export class ReadOnlyRuletreeFeatureStructureFallbackNamesService
  implements FunctionProperties<RuletreeFeatureStructureFallbackNamesService>
{
  getFallbackName(): Observable<string | undefined> {
    return of(undefined);
  }

  getFallbackNames(): Observable<Index<string>> {
    return of({});
  }
}
