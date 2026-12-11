import { ChatSegment } from "@mm/features/ai/types/chat-segment.types";

const RULE_MARKER_SOURCE = "⟦RULE:([^⟧]+)⟧";

export function splitByRuleMarkers(content: string | null | undefined): ChatSegment[] {
  const segments: ChatSegment[] = [];
  if (!content) {
    return segments;
  }
  const regex = new RegExp(RULE_MARKER_SOURCE, "g");
  let lastIndex = 0;
  let match: RegExpExecArray | null;
  while ((match = regex.exec(content)) !== null) {
    const markerId = match[1];
    const full = match[0];
    if (markerId === undefined || full === undefined) {
      break;
    }
    if (match.index > lastIndex) {
      segments.push({ kind: "markdown", text: content.slice(lastIndex, match.index) });
    }
    segments.push({ kind: "rule", markerId });
    lastIndex = match.index + full.length;
  }
  if (lastIndex < content.length) {
    segments.push({ kind: "markdown", text: content.slice(lastIndex) });
  }
  return segments;
}
