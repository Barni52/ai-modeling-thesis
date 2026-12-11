import { NgTemplateOutlet } from "@angular/common";
import { ChangeDetectionStrategy, Component, computed, input, Signal } from "@angular/core";
import { ChatRuleComponent } from "@mm/features/ai/components/chat-rule/chat-rule.component";
import { AttachmentIconPipe } from "@mm/features/ai/pipes/attachment-icon.pipe";
import { MarkdownPipe } from "@mm/features/ai/pipes/markdown.pipe";
import { ResolvedChatSegment } from "@mm/features/ai/types/chat-segment.types";
import { RenderedRule } from "@mm/features/ai/types/rendered-rule.types";
import { splitByRuleMarkers } from "@mm/features/ai/util/chat-segments.util";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";

@Component({
  selector: "mm-chat-bubble",
  imports: [MarkdownPipe, AttachmentIconPipe, IconComponent, ChatRuleComponent, NgTemplateOutlet],
  templateUrl: "./chat-bubble.component.html",
  styleUrl: "./chat-bubble.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ChatBubbleComponent {
  readonly $content = input<string>("");
  readonly $isLoadingResponse = input<boolean>(false);
  readonly $fileNames = input<string[] | undefined>(undefined);
  readonly $glare = input<boolean>(false);
  readonly $referencedRules = input<RenderedRule[] | undefined>(undefined);

  protected readonly $segments: Signal<ResolvedChatSegment[]> = computed<ResolvedChatSegment[]>(
    () => {
      const rules = this.$referencedRules();
      return splitByRuleMarkers(this.$content()).map((segment) =>
        segment.kind === "markdown"
          ? { kind: "markdown", text: segment.text }
          : { kind: "rule", rule: rules?.find((rule) => rule.markerId === segment.markerId) }
      );
    }
  );
}
