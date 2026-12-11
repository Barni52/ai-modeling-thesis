import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DOCUMENT,
  inject,
  Signal,
} from "@angular/core";
import { toSignal } from "@angular/core/rxjs-interop";
import { TranslatePipe } from "@merlin-ng-libs/sdk-experimental/util";
import { Translatable, TranslationKey } from "@merlin-ng-libs/sdk/util";
import { ClipboardService } from "@mm/core/browser/clipboard/clipboard.service";
import {
  EXPANSION_PANEL_ID_AI_CHAT,
  EXPANSION_PANEL_ID_FEATURE_STRUCTURE_SECTION,
} from "@mm/core/state/expansion/expansion-ids.constants";
import { ExpansionSelectors } from "@mm/core/state/expansion/expansion.selectors";
import { AiChatViewComponent } from "@mm/features/ai/components/ai-chat-view/ai-chat-view.component";
import { AiChangesFacadeService } from "@mm/features/ai/services/ai-changes-facade.service";
import { AiFacadeService } from "@mm/features/ai/services/ai-facade.service";
import { AiSessionService } from "@mm/features/ai/services/ai-session.service";
import {
  ExpansionPanelComponent,
  ExpansionPanelResizable,
  ExpansionPanelResizableData,
} from "@mm/shared/expansion-panel/expansion-panel.component";
import { IconComponent } from "@mm/shared/icon/icon/icon.component";
import { ListMenuComponent, ListMenuItemsInput } from "@mm/shared/list-menu/list-menu.component";
import { MenuItem } from "@mm/shared/menu/menu-item";
import { Store } from "@ngrx/store";

const PANEL_MIN_HEIGHT_PX = 320;
const PANEL_MAX_HEIGHT_RATIO = 0.7;
const PANEL_FLEX_EXPANDED = "3 1 0";
const PANEL_FLEX_COLLAPSED = "0 0 auto";

@Component({
  selector: "mm-ai-panel",
  imports: [
    ExpansionPanelComponent,
    AiChatViewComponent,
    IconComponent,
    ListMenuComponent,
    TranslatePipe,
  ],
  templateUrl: "./ai-panel.component.html",
  styleUrl: "./ai-panel.component.scss",
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { "[style.flex]": "$panelFlex()" },
})
export class AiPanelComponent {
  private readonly changesFacade = inject(AiChangesFacadeService);
  private readonly chatFacade = inject(AiFacadeService);
  private readonly clipboardService = inject(ClipboardService);
  private readonly documentRef = inject<Document>(DOCUMENT);
  private readonly session = inject(AiSessionService);
  private readonly store = inject(Store);

  protected readonly panelId = EXPANSION_PANEL_ID_AI_CHAT;

  protected readonly $llmActive: Signal<boolean> = toSignal(this.session.streamLlmActive(), {
    initialValue: false,
  });

  private readonly $mcpUrl: Signal<string> = this.session.$mcpUrl;
  protected readonly $unreviewedChangeCount: Signal<number> =
    this.changesFacade.$unreviewedChangeCount;

  protected readonly $unreviewedChangeText: Signal<Translatable> = computed(() => {
    const count = this.$unreviewedChangeCount();
    return count === 1
      ? new TranslationKey("AI.CHANGES.UNREVIEWED_ONE")
      : new TranslationKey("AI.CHANGES.UNREVIEWED", { count });
  });

  protected readonly menuItems: ListMenuItemsInput = () => this.buildMenuGroups();

  private readonly resizableConfig: ExpansionPanelResizable = {
    resizable: true,
    triggerPosition: "top",
    heightNotResizedPx: Math.round(this.documentRef.documentElement.clientHeight / 2),
    minHeight: PANEL_MIN_HEIGHT_PX,
    maxHeight: Math.round(this.documentRef.documentElement.clientHeight * PANEL_MAX_HEIGHT_RATIO),
  };

  private readonly $expanded: Signal<boolean | undefined> = this.store.selectSignal(
    ExpansionSelectors.selectExpansionForId(this.panelId)
  );

  private readonly $featureStructureExpanded: Signal<boolean | undefined> = this.store.selectSignal(
    ExpansionSelectors.selectExpansionForId(EXPANSION_PANEL_ID_FEATURE_STRUCTURE_SECTION)
  );

  protected readonly $resizableData: Signal<ExpansionPanelResizableData> = computed(() =>
    (this.$featureStructureExpanded() ?? true) ? this.resizableConfig : { resizable: false }
  );

  protected readonly $panelFlex: Signal<string> = computed(() =>
    this.$llmActive() && (this.$expanded() ?? false) && !(this.$featureStructureExpanded() ?? true)
      ? PANEL_FLEX_EXPANDED
      : PANEL_FLEX_COLLAPSED
  );

  protected openChanges(): void {
    this.changesFacade.openChangesDialog();
  }

  private clearChat(): void {
    this.chatFacade.clearChat();
  }

  private copyMcpUrl(): void {
    this.clipboardService.copyPlainText(this.$mcpUrl());
  }

  private buildMenuGroups(): MenuItem[][] {
    const actions: MenuItem[] = [
      {
        id: "review-ai-changes",
        text: new TranslationKey("AI.CHANGES.OPEN_TOOLTIP"),
        icon: "mm_reset_changes_action",
        onClick: () => this.openChanges(),
      },
    ];
    if (this.$mcpUrl()) {
      actions.push({
        id: "copy-mcp-url",
        text: new TranslationKey("AI.MCP.COPY_URL_TOOLTIP"),
        icon: "mm_copy_action",
        onClick: () => this.copyMcpUrl(),
      });
    }
    return [
      actions,
      [
        {
          id: "clear-chat",
          text: new TranslationKey("AI.CLEAR_CHAT_TOOLTIP"),
          icon: "mm_trash",
          color: "var(--negative-color)",
          onClick: () => this.clearChat(),
        },
      ],
    ];
  }
}
