import { ChangeDetectionStrategy, Component, inject } from "@angular/core";
import { ChatContainerComponent } from "@mm/features/ai/components/chat-container/chat-container.component";
import { ChatInputComponent } from "@mm/features/ai/components/chat-input/chat-input.component";
import { PlanStripComponent } from "@mm/features/ai/components/plan-strip/plan-strip.component";
import { AiFacadeService } from "@mm/features/ai/services/ai-facade.service";
import { ChatMessagePayload } from "@mm/features/ai/types/chat.types";

@Component({
  selector: "mm-ai-chat-view",
  imports: [ChatContainerComponent, ChatInputComponent, PlanStripComponent],
  templateUrl: "./ai-chat-view.component.html",
  styleUrl: "./ai-chat-view.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AiChatViewComponent {
  protected readonly facade = inject(AiFacadeService);

  protected sendNewMessage(payload: ChatMessagePayload): void {
    this.facade.submitMessage(payload.text, payload.files, payload.selection);
  }

  protected stopGenerating(): void {
    this.facade.stopResponse();
  }
}
