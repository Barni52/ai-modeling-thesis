import { ChangeDetectionStrategy, Component, computed, input } from "@angular/core";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { ChatRuleComponent } from "@mm/features/ai/components/chat-rule/chat-rule.component";
import { RulePreview } from "@mm/features/ai/types/ai-changes.types";

@Component({
  selector: "mm-ai-changes-rule-row",
  imports: [TranslatePipe, ChatRuleComponent],
  templateUrl: "./ai-changes-rule-row.component.html",
  styleUrl: "./ai-changes-rule-row.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { "[class]": "$rule().status" },
})
export class AiChangesRuleRowComponent {
  readonly $rule = input.required<RulePreview>();

  protected readonly $showBeforeAfter = computed(() => {
    const rule = this.$rule();
    return !!rule.rendered && !!rule.renderedBefore;
  });
}
