export type TodoStatus = "pending" | "active" | "done";

export interface TodoItem {
  label: string;
  status: TodoStatus;
}

export interface PlanDocument {
  markdown: string;
}

export type PlanStage = "none" | "ready" | "executing" | "complete";

export interface ParsedPlan {
  goal: string | null;
  steps: string[];
}
