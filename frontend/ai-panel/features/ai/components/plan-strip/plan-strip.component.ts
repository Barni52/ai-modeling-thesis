import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  linkedSignal,
  Signal,
  WritableSignal,
} from "@angular/core";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { Translatable, TranslationKey } from "@merlin-ng-libs/sdk/util";
import { MarkdownPipe } from "@mm/features/ai/pipes/markdown.pipe";
import { AiChangesFacadeService } from "@mm/features/ai/services/ai-changes-facade.service";
import { AiPlanFacadeService } from "@mm/features/ai/services/ai-plan-facade.service";
import { ParsedPlan, PlanStage, TodoItem } from "@mm/features/ai/types/plan.types";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";

@Component({
  selector: "mm-plan-strip",
  imports: [IconComponent, MarkdownPipe, TranslatePipe],
  templateUrl: "./plan-strip.component.html",
  styleUrl: "./plan-strip.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PlanStripComponent {
  private readonly changesFacade = inject(AiChangesFacadeService);
  private readonly planFacade = inject(AiPlanFacadeService);

  protected readonly $stage: Signal<PlanStage> = this.planFacade.$planStage;
  protected readonly $planDoc: Signal<string | null> = this.planFacade.$planDoc;
  protected readonly $todos: Signal<TodoItem[]> = this.planFacade.$todos;
  protected readonly $isResponseLoading: Signal<boolean> = this.planFacade.$isResponseLoading;

  private readonly $parsedPlan: Signal<ParsedPlan | null> = this.planFacade.$parsedPlan;

  protected readonly $isExpanded: WritableSignal<boolean> = linkedSignal(
    () => this.$stage() === "ready"
  );

  protected readonly $showsMarkdown: WritableSignal<boolean> = linkedSignal({
    source: this.$stage,
    computation: () => false,
  });

  protected readonly $goal: Signal<string | null> = computed(
    () => this.$parsedPlan()?.goal ?? null
  );

  protected readonly $steps: Signal<string[]> = computed(() => this.$parsedPlan()?.steps ?? []);

  protected readonly $hasSteps: Signal<boolean> = computed(() => this.$steps().length > 0);

  protected readonly $showsStepList: Signal<boolean> = computed(
    () => this.$hasSteps() && !this.$showsMarkdown()
  );

  protected readonly $stepCountText: Signal<Translatable | null> = computed(() => {
    const count = this.$steps().length;
    if (count === 0) {
      return null;
    }
    return count === 1
      ? new TranslationKey("AI.PLAN.STEP_COUNT_ONE")
      : new TranslationKey("AI.PLAN.STEP_COUNT", { count });
  });

  protected readonly $total: Signal<number> = computed(() => this.$todos().length);

  protected readonly $doneCount: Signal<number> = computed(
    () => this.$todos().filter((todo) => todo.status === "done").length
  );

  protected readonly $currentTodo: Signal<TodoItem | null> = computed(() => {
    const items = this.$todos();
    return (
      items.find((todo) => todo.status === "active") ??
      items.find((todo) => todo.status === "pending") ??
      items[items.length - 1] ??
      null
    );
  });

  protected readonly $progressPercent: Signal<number> = computed(() => {
    const total = this.$total();
    return total === 0 ? 0 : Math.round((this.$doneCount() / total) * 100);
  });

  protected toggleExpanded(): void {
    this.$isExpanded.update((expanded) => !expanded);
  }

  protected toggleMarkdownView(): void {
    this.$showsMarkdown.update((shows) => !shows);
  }

  protected execute(): void {
    this.planFacade.executePlan();
  }

  protected clear(): void {
    this.planFacade.clearPlan();
  }

  protected dismiss(): void {
    this.planFacade.dismissCompletedPlan();
  }

  protected reviewChanges(): void {
    this.changesFacade.openChangesDialog();
  }
}
