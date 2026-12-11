import { HttpBackend, HttpClient, HttpHeaders, HttpParams } from "@angular/common/http";
import { inject, Injectable } from "@angular/core";
import { AI_API_BASE } from "@mm/features/ai/types/ai-api.constants";
import type {
  AiChangeMarkersResponse,
  ChangesPreview,
  ChangeTurn,
  RevertResult,
} from "@mm/features/ai/types/ai-changes.types";
import type { ModeId } from "@mm/features/ai/types/chat-mode.types";
import type { ChatMessage } from "@mm/features/ai/types/chat.types";
import type { ModelSelection, ProviderCatalogEntry } from "@mm/features/ai/types/llm.types";
import type { PlanDocument } from "@mm/features/ai/types/plan.types";
import { Observable } from "rxjs";

@Injectable({
  providedIn: "root",
})
export class AiApiService {
  private readonly apiUrl = `${AI_API_BASE}/api/messages`;
  private readonly llmUrl = `${AI_API_BASE}/api/llm`;
  private readonly changesUrl = `${AI_API_BASE}/api/changes`;
  protected readonly http = inject(HttpClient);
  private readonly httpBackend = inject(HttpBackend);
  private readonly isolatedHttp = new HttpClient(this.httpBackend);

  sendMessage(
    workspaceId: string,
    message: ChatMessage,
    files?: File[],
    selection?: ModelSelection,
    modeId?: ModeId
  ): Observable<ChatMessage> {
    const formData = new FormData();

    formData.append("message", JSON.stringify(message));

    if (files && files.length > 0) {
      files.forEach((file) => {
        formData.append("files", file, file.name);
      });
    }

    if (selection?.provider) {
      formData.append("provider", selection.provider);
    }
    if (selection?.modelName) {
      formData.append("modelName", selection.modelName);
    }
    if (modeId) {
      formData.append("modeId", modeId);
    }

    return this.isolatedHttp.post<ChatMessage>(`${this.apiUrl}/${workspaceId}/send`, formData);
  }

  getHistory(workspaceId: string, token: string): Observable<ChatMessage[]> {
    const headers = new HttpHeaders({
      Authorization: `Bearer ${token}`,
    });

    return this.http.get<ChatMessage[]>(this.apiUrl + "/" + workspaceId + "/history", { headers });
  }

  clearHistory(workspaceId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${workspaceId}/history`);
  }

  getPlan(workspaceId: string, token: string): Observable<PlanDocument> {
    const headers = new HttpHeaders({
      Authorization: `Bearer ${token}`,
    });

    return this.http.get<PlanDocument>(`${this.apiUrl}/${workspaceId}/plan`, { headers });
  }

  clearPlan(workspaceId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${workspaceId}/plan`);
  }

  stopResponse(workspaceId: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/${workspaceId}/stop`, {});
  }

  sync(token: string, workspaceId: string, userId: string): Observable<string> {
    const headers = new HttpHeaders({
      Authorization: `Bearer ${token}`,
    });

    return this.http.post(
      this.apiUrl + "/sync",
      { workspaceId, userId },
      { headers, responseType: "text" }
    );
  }

  refreshToken(workspaceId: string, token: string): Observable<void> {
    const headers = new HttpHeaders({
      Authorization: `Bearer ${token}`,
    });

    return this.http.post<void>(`${this.apiUrl}/${workspaceId}/refresh-token`, {}, { headers });
  }

  getChangeMarkers(workspaceId: string, token: string): Observable<AiChangeMarkersResponse> {
    const headers = new HttpHeaders({
      Authorization: `Bearer ${token}`,
    });

    return this.http.get<AiChangeMarkersResponse>(`${this.changesUrl}/${workspaceId}/markers`, {
      headers,
    });
  }

  getChanges(workspaceId: string, token: string): Observable<ChangeTurn[]> {
    const headers = new HttpHeaders({
      Authorization: `Bearer ${token}`,
    });

    return this.http.get<ChangeTurn[]>(`${this.changesUrl}/${workspaceId}`, { headers });
  }

  getChangesPreview(
    workspaceId: string,
    anchorTurnId: string,
    token: string
  ): Observable<ChangesPreview> {
    const headers = new HttpHeaders({
      Authorization: `Bearer ${token}`,
    });
    const params = new HttpParams().set("anchorTurnId", anchorTurnId);

    return this.http.get<ChangesPreview>(`${this.changesUrl}/${workspaceId}/preview`, {
      headers,
      params,
    });
  }

  acknowledgeChanges(workspaceId: string, upToTurnId: string): Observable<void> {
    return this.http.post<void>(`${this.changesUrl}/${workspaceId}/acknowledge`, { upToTurnId });
  }

  revertChanges(workspaceId: string, anchorTurnId: string): Observable<RevertResult> {
    return this.http.post<RevertResult>(`${this.changesUrl}/${workspaceId}/revert`, {
      anchorTurnId,
    });
  }

  getSupportedModels(): Observable<ProviderCatalogEntry[]> {
    return this.http.get<ProviderCatalogEntry[]>(`${this.llmUrl}/models`);
  }

  llmActive(): Observable<boolean> {
    return this.http.get<boolean>(`${this.llmUrl}/active`);
  }
}
