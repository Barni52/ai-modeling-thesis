import {
  afterNextRender,
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  ElementRef,
  inject,
  input,
  NgZone,
  Signal,
} from "@angular/core";
import { ReadonlyEditorService } from "@mm/core/editor/readonly/readonly-editor.service";
import { LoggingService } from "@mm/core/logging/logging.service";
import { ChatRuleFeatureStructureContextService } from "@mm/features/ai/rule-rendering/chat-rule-feature-structure-context.service";
import { ReadOnlyEditorService } from "@mm/features/ai/rule-rendering/read-only-editor.service";
import { ReadOnlyRuleDragFacadeService } from "@mm/features/ai/rule-rendering/read-only-rule-drag-facade.service";
import { ReadOnlyRuleOperationPrimitiveModelFactoryService } from "@mm/features/ai/rule-rendering/read-only-rule-operation-primitive-model-factory.service";
import { ReadOnlyRuleSelectionService } from "@mm/features/ai/rule-rendering/read-only-rule-selection.service";
import { ReadOnlyRuleSheetModificationState } from "@mm/features/ai/rule-rendering/read-only-rule-sheet-modification-state";
import { ReadOnlyRuletreeFeatureStructureFallbackNamesService } from "@mm/features/ai/rule-rendering/read-only-ruletree-feature-structure-fallback-names.service";
import { ReadOnlyRuletreeReferenceNavigationService } from "@mm/features/ai/rule-rendering/read-only-ruletree-reference-navigation.service";
import { ReadOnlyRuletreeTestingService } from "@mm/features/ai/rule-rendering/read-only-ruletree-testing.service";
import { ReadOnlyTestingRuleDragService } from "@mm/features/ai/rule-rendering/read-only-testing-rule-drag.service";
import { CHAT_RULETREE_EDITOR_STORE_PROVIDERS } from "@mm/features/ai/store/chat-ruletree-editor.store";
import { RenderedRule } from "@mm/features/ai/types/rendered-rule.types";
import { ConditionalStateReferenceResolverService } from "@mm/features/editors/ruletree-editors/shared/conditional-state-references/conditional-state-reference-resolver.service";
import { DefaultRulePrimitiveRegistryService } from "@mm/features/editors/ruletree-editors/shared/default-rule-primitive-registry.service";
import { RuletreeFeatureStructureContextService } from "@mm/features/editors/ruletree-editors/shared/feature-structure/ruletree-feature-structure-context.service";
import { RuletreeFeatureStructureFallbackNamesService } from "@mm/features/editors/ruletree-editors/shared/feature-structure/ruletree-feature-structure-fallback-names.service";
import { RULETREE_ZOOM } from "@mm/features/editors/ruletree-editors/shared/ruletree-editor-rules/ruletree-zoom.type";
import { RuletreeTestingService } from "@mm/features/editors/ruletree-editors/shared/ruletree-integration-testing/ruletree-testing.service";
import { TestingRuleDragService } from "@mm/features/editors/ruletree-editors/shared/ruletree-integration-testing/testing-rule-drag.service";
import { RuletreeApiConverter } from "@mm/features/editors/ruletree-editors/shared/services/ruletree-api-converter";
import { RulePrimitiveViewModelBuilderRegistry } from "@mm/features/editors/ruletree-editors/shared/view-model-builders/primitives/rule-primitive-view-model-builder-registry";
import { RuleElementViewModelBuilder } from "@mm/features/editors/ruletree-editors/shared/view-model-builders/rule-element-view-model.builder";
import { RuleContextMenuService } from "@mm/features/rule-context-menu/rule-context-menu.service";
import { MouseRuleDragService } from "@mm/features/rule-drag-drop/mouse-rule-drag.service";
import { RuleDragFacadeService } from "@mm/features/rule-drag-drop/rule-drag-facade.service";
import { RuleOperationPrimitiveModelFactoryService } from "@mm/features/rule-drag-drop/rule-operations/primitive-model-factory/rule-operation-primitive-model-factory.service";
import { RuleSheetModificationState } from "@mm/features/rule-drag-drop/rule-operations/rule-sheet-modification-state";
import { CommentPrimitiveService } from "@mm/features/rule-renderer/rule-primitives/comment-primitive/comment-primitive.service";
import { RuletreeReferenceNavigationService } from "@mm/features/rule-renderer/rule-primitives/conditional-state-ruletree-reference-primitive/ruletree-reference-navigation.service";
import { ConstantRulePrimitiveService } from "@mm/features/rule-renderer/rule-primitives/constant-rule-primitive/constant-rule-primitive.service";
import { RulePrimitiveRegistryService } from "@mm/features/rule-renderer/rule-primitives/rule-primitive-registry.service";
import { RuleConnectionsService } from "@mm/features/rule-renderer/rule-structure/rule-connection/rule-connections.service";
import { RuleStructureOutletDirective } from "@mm/features/rule-renderer/rule-structure/rule-structure-outlet.directive";
import { RulesStructureService } from "@mm/features/rule-renderer/rule-structure/rules-structure.service";
import { RuleNodeContentSizeService } from "@mm/features/rule-renderer/services/rule-node-content-size.service";
import { RuleElementViewModel } from "@mm/features/rule-renderer/types/rule-element-view-model.types";
import { RuleSelectionService } from "@mm/features/rule-selection/rule-selection.service";
import { BehaviorSubject } from "rxjs";

@Component({
  selector: "mm-chat-rule",
  imports: [RuleStructureOutletDirective],
  templateUrl: "./chat-rule.component.html",
  styleUrl: "./chat-rule.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { "[class.graph-rendered]": "!!$viewModel()" },
  providers: [
    RulesStructureService,
    RuleConnectionsService,
    RuleNodeContentSizeService,
    RuleContextMenuService,
    MouseRuleDragService,
    ConditionalStateReferenceResolverService,
    { provide: RulePrimitiveRegistryService, useClass: DefaultRulePrimitiveRegistryService },
    { provide: RULETREE_ZOOM, useValue: new BehaviorSubject<number>(0.8) },
    ChatRuleFeatureStructureContextService,
    {
      provide: RuletreeFeatureStructureContextService,
      useExisting: ChatRuleFeatureStructureContextService,
    },
    ReadOnlyRuleSelectionService,
    { provide: RuleSelectionService, useExisting: ReadOnlyRuleSelectionService },
    ReadOnlyRuleDragFacadeService,
    { provide: RuleDragFacadeService, useExisting: ReadOnlyRuleDragFacadeService },
    {
      provide: RuleOperationPrimitiveModelFactoryService,
      useClass: ReadOnlyRuleOperationPrimitiveModelFactoryService,
    },
    { provide: RuleSheetModificationState, useClass: ReadOnlyRuleSheetModificationState },
    {
      provide: RuletreeFeatureStructureFallbackNamesService,
      useClass: ReadOnlyRuletreeFeatureStructureFallbackNamesService,
    },
    { provide: ReadonlyEditorService, useClass: ReadOnlyEditorService },
    ...CHAT_RULETREE_EDITOR_STORE_PROVIDERS,
    { provide: TestingRuleDragService, useClass: ReadOnlyTestingRuleDragService },
    { provide: RuletreeTestingService, useClass: ReadOnlyRuletreeTestingService },
    CommentPrimitiveService,
    ConstantRulePrimitiveService,
    {
      provide: RuletreeReferenceNavigationService,
      useClass: ReadOnlyRuletreeReferenceNavigationService,
    },
  ],
})
export class ChatRuleComponent {
  readonly $rule = input.required<RenderedRule>();

  private readonly featureStructure = inject(ChatRuleFeatureStructureContextService);
  private readonly rulesStructure = inject(RulesStructureService);
  private readonly connectionsService = inject(RuleConnectionsService);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly logging = inject(LoggingService);
  private readonly ngZone = inject(NgZone);
  private readonly destroyRef = inject(DestroyRef);

  private resizeObserver: ResizeObserver | undefined;

  protected readonly $viewModel: Signal<RuleElementViewModel | null> =
    computed<RuleElementViewModel | null>(() => {
      const rule = this.$rule();
      try {
        const model = RuletreeApiConverter.toRuleModel(rule.graph);
        return new RuleElementViewModelBuilder(
          model,
          RulePrimitiveViewModelBuilderRegistry.getRegisteredBuilders(),
          []
        ).build();
      } catch (error: any) {
        // A rule the AI emitted can be structurally invalid; the bubble then falls back to the
        // plain-text gloss instead of failing the whole message.
        this.logging.logWarning({
          message: `Could not render the AI rule "${rule.markerId}"`,
          cause: error,
        });
        return null;
      }
    });

  protected readonly $ruleId: Signal<string> = computed(() => this.$rule().graph.id ?? "");

  constructor() {
    effect(() => {
      this.featureStructure.setMetadata(this.$rule().metadata);
      const viewModel = this.$viewModel();
      if (viewModel) {
        this.rulesStructure.setData([], { [this.$ruleId()]: viewModel });
      }
    });

    afterNextRender(() => {
      this.ngZone.runOutsideAngular(() => {
        this.resizeObserver = new ResizeObserver(() => this.connectionsService.scheduleRender());
        this.resizeObserver.observe(this.host.nativeElement);
      });
      this.connectionsService.scheduleRender();
    });

    this.destroyRef.onDestroy(() => this.resizeObserver?.disconnect());
  }
}
