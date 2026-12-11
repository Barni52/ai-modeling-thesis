import {
  afterNextRender,
  AfterViewChecked,
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  inject,
  input,
  NgZone,
  viewChild,
} from "@angular/core";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { ChatBubbleComponent } from "@mm/features/ai/components/chat-bubble/chat-bubble.component";
import { ChatMessage } from "@mm/features/ai/types/chat.types";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";

/**
 * Distance from the bottom, in pixels, within which the transcript still counts as "pinned"
 * and keeps following new content. Further up the user is reading back and must not be
 * scrolled away while a response streams in.
 */
const AUTOSCROLL_THRESHOLD_PX = 48;

@Component({
  selector: "mm-chat-container",
  imports: [ChatBubbleComponent, IconComponent, TranslatePipe],
  templateUrl: "./chat-container.component.html",
  styleUrl: "./chat-container.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ChatContainerComponent implements AfterViewChecked {
  readonly $chatMessages = input<ChatMessage[]>([]);
  readonly $isResponseLoading = input<boolean>(false);
  readonly $loadingActivity = input<string | null>(null);
  readonly $streamingContent = input<string | null>(null);
  readonly $streamingIsFinal = input<boolean>(false);

  private readonly destroyRef = inject(DestroyRef);
  private readonly ngZone = inject(NgZone);

  private readonly $scrollContainer = viewChild<ElementRef<HTMLDivElement>>("scrollContainer");

  private isPinnedToBottom = true;

  constructor() {
    afterNextRender(() => this.observeScrollPosition());
  }

  ngAfterViewChecked(): void {
    this.followNewContent();
  }

  /**
   * Tracked outside Angular: scroll fires far too often to be worth a change-detection pass,
   * and the result is only read back during the next view check.
   */
  private observeScrollPosition(): void {
    const container = this.$scrollContainer()?.nativeElement;
    if (!container) {
      return;
    }
    const onScroll = (): void => {
      const distanceFromBottom =
        container.scrollHeight - container.scrollTop - container.clientHeight;
      this.isPinnedToBottom = distanceFromBottom <= AUTOSCROLL_THRESHOLD_PX;
    };
    this.ngZone.runOutsideAngular(() =>
      container.addEventListener("scroll", onScroll, { passive: true })
    );
    this.destroyRef.onDestroy(() => container.removeEventListener("scroll", onScroll));
  }

  private followNewContent(): void {
    const container = this.$scrollContainer()?.nativeElement;
    if (!container || !this.isPinnedToBottom) {
      return;
    }
    container.scrollTop = container.scrollHeight;
  }
}
