import { inject, Injectable, Signal, signal } from "@angular/core";
import { FilesStore } from "@mm/core/data-access/files/files.store";
import { ChatStore } from "@mm/features/ai/store/chat.store";
import { AI_API_BASE } from "@mm/features/ai/types/ai-api.constants";
import { TodoItem } from "@mm/features/ai/types/plan.types";

const TOOL_DESCRIPTORS: Record<string, (data: Record<string, unknown>) => string> = {
  getProductStructure: (d) =>
    `Reading product${d["productPath"] ? ` \`${d["productPath"]}\`` : ""}…`,
  getAllElements: () => "Listing workspace…",
  getRules: (d) => `Reading rules${d["productPath"] ? ` of \`${d["productPath"]}\`` : ""}…`,
  getStructuralRules: (d) =>
    `Reading structural rules${d["productPath"] ? ` of \`${d["productPath"]}\`` : ""}…`,
  getRuleGrammarCheatsheet: () => "Reading rule grammar…",
  runWorkspaceCheckers: () => "Validating workspace…",
  createProduct: () => "Creating product…",
  createKnowledgeModule: () => "Creating knowledge module…",
  createProject: () => "Creating project…",
  deleteProject: () => "Deleting project…",
  deleteFile: () => "Deleting file…",
  saveAndCloseFile: () => "Saving file…",
  createFolder: () => "Creating folder…",
  deleteFolder: () => "Deleting folder…",
  moveFolder: () => "Moving folder…",
  moveFile: () => "Moving file…",
  editProductStructure: () => "Updating feature structure…",
  editRules: () => "Updating rules…",
  editRuleBoxes: () => "Updating rule boxes…",
  addBasedOnRule: () => "Adding inheritance relationship…",
  addConsistsOfRule: () => "Adding composition relationship…",
  addInfluencesRule: () => "Adding dependency relationship…",
  deleteStructuralRule: () => "Deleting relationship…",
  getRegressionGrammar: () => "Reading test grammar…",
  createRegressionTest: () => "Creating regression test…",
  readRegressionTest: () => "Reading regression test…",
  editRegressionTest: () => "Updating regression test…",
  runRegressionTest: () => "Running regression test…",
  checkModelLoads: () => "Checking the model loads…",
  publishWorkspace: () => "Publishing workspace…",
  listConfigPages: () => "Listing settings pages…",
  readConfigPage: () => "Reading settings…",
  editConfigPage: () => "Updating settings…",
  createConfigFile: () => "Creating settings file…",
  getTranslationDefinition: () => "Reading localization setup…",
  readTranslationTable: () => "Reading translations…",
  setTranslations: () => "Updating translations…",
  activateLocale: () => "Activating locale…",
  deactivateLocale: () => "Deactivating locale…",
  activateTranslationType: () => "Activating translation type…",
  deactivateTranslationType: () => "Deactivating translation type…",
  createTranslationTable: () => "Creating translation table…",
  writePlan: () => "Updating plan…",
  readPlan: () => "Reading plan…",
  updateTodos: () => "Updating checklist…",
};

@Injectable({
  providedIn: "root",
})
export class AiSseService {
  private readonly baseUrl = `${AI_API_BASE}/api/sse`;
  private readonly chatStore = inject(ChatStore);
  private readonly filesStore = inject(FilesStore);

  private readonly $activityState = signal<string | null>(null);
  readonly $activity: Signal<string | null> = this.$activityState.asReadonly();

  private eventSource: EventSource | null = null;
  private currentChannelId: string | null = null;
  private refreshHandler: (() => void) | null = null;
  private markersRefreshHandler: (() => void) | null = null;

  setRefreshHandler(handler: (() => void) | null): void {
    this.refreshHandler = handler;
  }

  setMarkersRefreshHandler(handler: (() => void) | null): void {
    this.markersRefreshHandler = handler;
  }

  connect(workspaceId: string): void {
    if (this.currentChannelId === workspaceId && this.eventSource) {
      return;
    }
    this.disconnect();
    this.currentChannelId = workspaceId;

    const es = new EventSource(`${this.baseUrl}/${workspaceId}`);
    this.eventSource = es;

    for (const [name, describe] of Object.entries(TOOL_DESCRIPTORS)) {
      es.addEventListener(`tool.${name}.start`, (e: MessageEvent) => {
        try {
          const payload = JSON.parse(e.data);
          const data = (payload?.data ?? {}) as Record<string, unknown>;
          this.$activityState.set(describe(data));
        } catch {
          /* empty */
        }
      });
    }

    es.addEventListener("chat.delta", (e: MessageEvent) => {
      try {
        const payload = JSON.parse(e.data);
        const data = (payload?.data ?? {}) as Record<string, unknown>;
        const text = typeof data["text"] === "string" ? (data["text"] as string) : "";
        const messageId =
          typeof data["messageId"] === "string" ? (data["messageId"] as string) : "";
        if (!messageId || !text) {
          return;
        }
        this.$activityState.set(null);
        this.chatStore.appendStreamingDelta(messageId, text);
      } catch {
        /* empty */
      }
    });

    es.addEventListener("chat.deltaReset", () => {
      this.chatStore.clearStreamingMessage();
    });

    es.addEventListener("chat.finalStart", (e: MessageEvent) => {
      try {
        const payload = JSON.parse(e.data);
        const data = (payload?.data ?? {}) as Record<string, unknown>;
        const messageId =
          typeof data["messageId"] === "string" ? (data["messageId"] as string) : "";
        if (!messageId) {
          return;
        }
        this.$activityState.set(null);
        this.chatStore.markStreamAsFinal(messageId);
      } catch {
        /* empty */
      }
    });

    es.addEventListener("plan.updated", (e: MessageEvent) => {
      try {
        const payload = JSON.parse(e.data);
        const data = (payload?.data ?? {}) as Record<string, unknown>;
        const markdown = typeof data["markdown"] === "string" ? (data["markdown"] as string) : "";
        this.chatStore.setPlanDoc(markdown);
      } catch {
        /* empty */
      }
    });

    es.addEventListener("todos.updated", (e: MessageEvent) => {
      try {
        const payload = JSON.parse(e.data);
        const data = (payload?.data ?? {}) as Record<string, unknown>;
        const items = Array.isArray(data["items"]) ? (data["items"] as TodoItem[]) : [];
        this.chatStore.setTodos(items);
      } catch {
        /* empty */
      }
    });

    es.addEventListener("chat.complete", () => {
      /* HTTP response is source of truth; store clears streamingMessage when it lands */
    });

    es.addEventListener("chat.error", () => {
      /* HTTP response carries the user-facing error; nothing to do here */
    });

    es.addEventListener("auth.tokenStale", () => {
      this.refreshHandler?.();
    });

    es.addEventListener("workspace.refresh", () => {
      this.filesStore.signalFetchWorkspaceElements();
      this.markersRefreshHandler?.();
    });

    es.addEventListener("changes.updated", () => {
      this.markersRefreshHandler?.();
    });
  }

  disconnect(): void {
    this.eventSource?.close();
    this.eventSource = null;
    this.currentChannelId = null;
    this.refreshHandler = null;
    this.markersRefreshHandler = null;
    this.$activityState.set(null);
    this.chatStore.clearStreamingMessage();
  }

  clearActivity(): void {
    this.$activityState.set(null);
  }
}
