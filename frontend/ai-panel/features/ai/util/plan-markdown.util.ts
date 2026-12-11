import { ParsedPlan } from "@mm/features/ai/types/plan.types";

const GOAL_HEADING = /^#{1,6}\s*goal\b\s*[:—–-]?\s*(.*)$/i;
const HEADING = /^#{1,6}\s+/;
const ORDERED_ITEM = /^\s{0,3}\d+[.)]\s+(.+)$/;
const CONTINUATION = /^\s+(\S.*)$/;

export function parsePlanMarkdown(markdown: string | null): ParsedPlan | null {
  if (!markdown || markdown.trim().length === 0) {
    return null;
  }
  const lines = markdown.replace(/\r\n?/g, "\n").split("\n");
  return {
    goal: extractGoal(lines),
    steps: extractSteps(lines),
  };
}

function extractGoal(lines: string[]): string | null {
  for (let index = 0; index < lines.length; index++) {
    const line = lines[index];
    if (line === undefined) {
      continue;
    }
    const heading = line.match(GOAL_HEADING);
    if (!heading) {
      continue;
    }
    const inline = (heading[1] ?? "").trim();
    if (inline.length > 0) {
      return stripInlineMarkdown(inline);
    }
    return collectGoalParagraph(lines, index + 1);
  }
  return null;
}

function collectGoalParagraph(lines: string[], startIndex: number): string | null {
  const parts: string[] = [];
  for (let index = startIndex; index < lines.length; index++) {
    const line = lines[index];
    if (line === undefined || HEADING.test(line) || ORDERED_ITEM.test(line)) {
      break;
    }
    const trimmed = line.trim();
    if (trimmed.length === 0) {
      if (parts.length > 0) {
        break;
      }
      continue;
    }
    parts.push(trimmed);
  }
  return parts.length > 0 ? stripInlineMarkdown(parts.join(" ")) : null;
}

function extractSteps(lines: string[]): string[] {
  const steps: string[] = [];
  let withinStep = false;
  for (const line of lines) {
    const item = line.match(ORDERED_ITEM);
    if (item) {
      steps.push(stripInlineMarkdown((item[1] ?? "").trim()));
      withinStep = true;
      continue;
    }
    const continuation = withinStep ? line.match(CONTINUATION) : null;
    if (continuation) {
      steps[steps.length - 1] += ` ${stripInlineMarkdown((continuation[1] ?? "").trim())}`;
    } else {
      withinStep = false;
    }
  }
  return steps;
}

function stripInlineMarkdown(text: string): string {
  return text
    .replace(/\*\*(.+?)\*\*/g, "$1")
    .replace(/__(.+?)__/g, "$1")
    .replace(/(?<![A-Za-z0-9])\*(?!\s)([^*\n]+?)(?<!\s)\*(?![A-Za-z0-9])/g, "$1")
    .replace(/(?<![A-Za-z0-9_])_(?!\s)([^_\n]+?)(?<!\s)_(?![A-Za-z0-9_])/g, "$1")
    .replace(/`([^`\n]*)`/g, "$1")
    .replace(/\[([^\]]+)\]\([^)\s]*\)/g, "$1");
}
