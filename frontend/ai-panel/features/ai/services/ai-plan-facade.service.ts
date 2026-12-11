import { inject, Injectable, Signal } from "@angular/core";
import { TranslationKey } from "@merlin-ng-libs/sdk/util";
import { TranslateService } from "@mm/core/i18n/translate.service";
import { AiFacadeService } from "@mm/features/ai/services/ai-facade.service";
import { AiWorkspaceContextService } from "@mm/features/ai/services/ai-workspace-context.service";
import { ChatStore } from "@mm/features/ai/store/chat.store";
import { ParsedPlan, PlanStage, TodoItem } from "@mm/features/ai/types/plan.types";

@Injectable({
  providedIn: "root",
})
export class AiPlanFacadeService {
  private readonly chatFacade = inject(AiFacadeService);
  private readonly chatStore = inject(ChatStore);
  private readonly translateService = inject(TranslateService);
  private readonly workspaceContext = inject(AiWorkspaceContextService);

  readonly $planDoc: Signal<string | null> = this.chatStore.$planDoc;
  readonly $parsedPlan: Signal<ParsedPlan | null> = this.chatStore.$parsedPlan;
  readonly $planStage: Signal<PlanStage> = this.chatStore.$planStage;
  readonly $todos: Signal<TodoItem[]> = this.chatStore.$todos;
  readonly $isResponseLoading: Signal<boolean> = this.chatStore.$isResponseLoading;

  executePlan(): void {
    if (this.chatFacade.$isResponseLoading()) {
      return;
    }
    this.chatFacade.setModeId("agent");
    const instruction = this.translateService.resolveTranslatable(
      new TranslationKey("AI.PLAN.EXECUTE_INSTRUCTION")
    );
    this.chatStore.startPlanRun();
    this.chatFacade.submitMessage(instruction, [], this.chatFacade.$selection());
  }

  clearPlan(): void {
    this.workspaceContext
      .streamForCurrentWorkspace((workspaceId) => this.chatStore.clearPlanDoc(workspaceId))
      .subscribe();
  }

  dismissCompletedPlan(): void {
    if (this.chatStore.$planDoc() !== null) {
      this.clearPlan();
    } else {
      this.chatStore.clearTodos();
    }
  }
}
