import { inject, Injectable } from "@angular/core";
import { LocalStorageService } from "@mm/core/browser/storage/local-storage/local-storage.service";
import { LoggingService } from "@mm/core/logging/logging.service";
import { PersistedAiPreferences } from "@mm/features/ai/types/ai-preferences.types";
import { VALID_MODE_IDS } from "@mm/features/ai/types/chat-mode.constants";
import { ModeId } from "@mm/features/ai/types/chat-mode.types";
import { VALID_PROVIDERS } from "@mm/features/ai/types/llm.constants";
import { LlmProvider, ModelSelection } from "@mm/features/ai/types/llm.types";

const AI_PREFERENCES_LOCAL_STORAGE_KEY = "m_model.ai_preferences";

function isModeId(value: unknown): value is ModeId {
  return typeof value === "string" && VALID_MODE_IDS.some((modeId) => modeId === value);
}

function isLlmProvider(value: unknown): value is LlmProvider {
  return typeof value === "string" && VALID_PROVIDERS.some((provider) => provider === value);
}

function isPersistedAiPreferences(value: unknown): value is PersistedAiPreferences {
  return value !== null && typeof value === "object";
}

@Injectable({
  providedIn: "root",
})
export class AiPreferencesStorageService {
  private readonly localStorage = inject(LocalStorageService);
  private readonly logging = inject(LoggingService);

  load(): PersistedAiPreferences {
    try {
      const raw = this.localStorage.getObject(
        AI_PREFERENCES_LOCAL_STORAGE_KEY,
        isPersistedAiPreferences
      );
      return raw ? this.sanitize(raw) : {};
    } catch (error: any) {
      this.logging.logError({
        message: "Failed to read AI preferences from local storage",
        cause: error,
      });
      this.localStorage.remove(AI_PREFERENCES_LOCAL_STORAGE_KEY);
      return {};
    }
  }

  write(preferences: PersistedAiPreferences): void {
    try {
      this.localStorage.setObject(AI_PREFERENCES_LOCAL_STORAGE_KEY, preferences);
    } catch (error: any) {
      this.logging.logError({
        message: "Failed to write AI preferences to local storage",
        cause: error,
      });
    }
  }

  private sanitize(raw: PersistedAiPreferences): PersistedAiPreferences {
    const sanitized: PersistedAiPreferences = {};
    if (isModeId(raw.modeId)) {
      sanitized.modeId = raw.modeId;
    }
    const selection = this.sanitizeSelection(raw.selection);
    if (selection) {
      sanitized.selection = selection;
    }
    return sanitized;
  }

  private sanitizeSelection(selection: ModelSelection | undefined): ModelSelection | undefined {
    if (!selection || !isLlmProvider(selection.provider)) {
      return undefined;
    }
    const { modelName } = selection;
    if (typeof modelName !== "string" || modelName.length === 0) {
      return undefined;
    }
    return { provider: selection.provider, modelName };
  }
}
