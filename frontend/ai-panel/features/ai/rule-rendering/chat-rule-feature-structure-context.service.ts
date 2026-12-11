import { Injectable } from "@angular/core";
import { Index, TranslationKey } from "@merlin-ng-libs/sdk/util";
import {
  FeatureStructureElement,
  WorkspaceConditionalElementInfo,
  WorkspaceProductOrModuleDetails,
  WorkspaceProductOrModuleInfo,
  WorkspaceQuoteParameter,
  WorkspaceQuoteParameterInfo,
} from "@mm/core/api/types/product-structure.types";
import { RenderedRuleElementMeta } from "@mm/features/ai/types/rendered-rule.types";
import { RuletreeFeatureStructureContextService } from "@mm/features/editors/ruletree-editors/shared/feature-structure/ruletree-feature-structure-context.service";
import { BehaviorSubject, map, Observable, of } from "rxjs";

@Injectable()
export class ChatRuleFeatureStructureContextService extends RuletreeFeatureStructureContextService {
  private readonly metadata$ = new BehaviorSubject<Record<string, RenderedRuleElementMeta>>({});

  setMetadata(metadata: Record<string, RenderedRuleElementMeta> | undefined): void {
    this.metadata$.next(metadata ?? {});
  }

  override streamName(id: string): Observable<string | undefined> {
    return this.metadata$.pipe(map((metadata) => metadata[id]?.name));
  }

  override streamElementParentName(id: string): Observable<string | undefined> {
    return this.metadata$.pipe(map((metadata) => metadata[id]?.parentName));
  }

  override streamFeatureStructureElementIndex(): Observable<Index<FeatureStructureElement>> {
    return this.metadata$.pipe(map((metadata) => this.buildElementIndex(metadata)));
  }

  override streamProductsAndModulesIndex(): Observable<Index<WorkspaceProductOrModuleInfo>> {
    return this.metadata$.pipe(map((metadata) => this.buildProductIndex(metadata)));
  }

  override streamConditionalElementIndex(): Observable<Index<WorkspaceConditionalElementInfo>> {
    return of({});
  }

  override streamFeatureStructureIndex(): Observable<Index<WorkspaceProductOrModuleDetails>> {
    return of({});
  }

  override streamQuoteParameterIndex(): Observable<Index<WorkspaceQuoteParameter>> {
    return of({});
  }

  override streamQuoteParameterFilesIndex(): Observable<Index<WorkspaceQuoteParameterInfo>> {
    return of({});
  }

  override streamVariableTypeDisplayName(): Observable<TranslationKey | undefined> {
    return of(undefined);
  }

  override streamQuoteParameterTypeDisplayName(): Observable<TranslationKey | undefined> {
    return of(undefined);
  }

  private buildElementIndex(
    metadata: Record<string, RenderedRuleElementMeta>
  ): Index<FeatureStructureElement> {
    const index: Index<FeatureStructureElement> = {};
    for (const [id, meta] of Object.entries(metadata)) {
      const element = this.toElement(id, meta);
      if (element) {
        index[id] = element;
      }
    }
    return index;
  }

  private buildProductIndex(
    metadata: Record<string, RenderedRuleElementMeta>
  ): Index<WorkspaceProductOrModuleInfo> {
    const index: Index<WorkspaceProductOrModuleInfo> = {};
    for (const [id, meta] of Object.entries(metadata)) {
      if (meta.kind === "PRODUCT" || meta.kind === "MODULE") {
        index[id] = {
          id,
          name: meta.name,
          location: "",
          type: meta.kind === "MODULE" ? "KNOWLEDGE_MODULE" : "PRODUCT",
        };
      }
    }
    return index;
  }

  private toElement(
    id: string,
    meta: RenderedRuleElementMeta
  ): FeatureStructureElement | undefined {
    switch (meta.kind) {
      case "FEATURE":
        return { id, name: meta.name, type: "FEATURE" };
      case "FOLDER":
        return { id, name: meta.name, type: "FOLDER" };
      case "VARIABLE":
        return { id, name: meta.name, type: "INT_VARIABLE" };
      case "CHARACTERISTIC":
        return { id, name: meta.name, type: "CHARACTERISTIC" };
      default:
        return undefined;
    }
  }
}
