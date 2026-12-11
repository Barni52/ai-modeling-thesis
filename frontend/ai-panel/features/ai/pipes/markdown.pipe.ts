import { Pipe, PipeTransform, inject } from "@angular/core";
import { DomSanitizer, SafeHtml } from "@angular/platform-browser";

const FENCED = "\x00F";
const INLINE_CODE = "\x00C";
const INLINE_HTML = "\x00H";
const END = "\x00";
const FINAL_ANSWER_TOKEN = "⟦ANSWER⟧";
const RULE_MARKER = /⟦RULE:[^⟧]+⟧/g;

interface ListItem {
  indent: number;
  ordered: boolean;
  start?: number;
  task: { checked: boolean } | null;
  content: string;
}

@Pipe({
  name: "markdown",
})
export class MarkdownPipe implements PipeTransform {
  private readonly sanitizer = inject(DomSanitizer);

  transform(value: string | null | undefined): SafeHtml {
    if (!value) {
      return "";
    }

    let html = value.replaceAll(FINAL_ANSWER_TOKEN, "").replace(RULE_MARKER, "");

    // Normalize newlines
    html = html.replace(/\r\n/g, "\n").replace(/\r/g, "\n");

    html = this.escapeHtml(html);

    // Extract code blocks to prevent paragraph splitting
    const fenced: { lang: string; code: string }[] = [];
    html = html.replace(/```([A-Za-z0-9_+-]*)\n([\s\S]*?)\n?```/g, (_m, lang, code) => {
      fenced.push({ lang, code });
      return `${FENCED}${fenced.length - 1}${END}`;
    });

    // Inline code
    const inlineCode: string[] = [];
    html = html.replace(/(`+)([^\n]+?)\1/g, (_m, _ticks, code) => {
      inlineCode.push(code.replace(/^ | $/g, ""));
      return `${INLINE_CODE}${inlineCode.length - 1}${END}`;
    });

    const inlineHtml: string[] = [];
    const stash = (snippet: string): string => {
      inlineHtml.push(snippet);
      return `${INLINE_HTML}${inlineHtml.length - 1}${END}`;
    };

    // Images
    html = html.replace(
      /!\[([^\]]*)\]\(([^)\s]+)(?:[ \t]+&quot;(.*?)&quot;)?\)/g,
      (_m, alt, src, title) => {
        const safeSrc = this.safeUrl(src);
        return stash(
          title
            ? `<img src="${safeSrc}" alt="${alt}" title="${title}">`
            : `<img src="${safeSrc}" alt="${alt}">`
        );
      }
    );

    // Links
    html = html.replace(
      /\[([^\]]+)\]\(([^)\s]+)(?:[ \t]+&quot;(.*?)&quot;)?\)/g,
      (_m, text, href, title) => {
        const safeHref = this.safeUrl(href);
        const titleAttr = title ? ` title="${title}"` : "";
        return stash(
          `<a href="${safeHref}" target="_blank" rel="noopener noreferrer"${titleAttr}>${this.applyInline(
            text
          )}</a>`
        );
      }
    );

    html = html.replace(/&lt;((?:https?|ftp|mailto):[^\s&]+?)&gt;/g, (_m, url) =>
      stash(`<a href="${this.safeUrl(url)}" target="_blank" rel="noopener noreferrer">${url}</a>`)
    );
    html = html.replace(
      /(^|[\s(])((?:https?|ftp):\/\/[^\s<>)]+[^\s<>).,;:!?])/g,
      (_m, lead, url) =>
        `${lead}${stash(
          `<a href="${this.safeUrl(url)}" target="_blank" rel="noopener noreferrer">${url}</a>`
        )}`
    );

    html = this.applyInline(html);

    // Headers
    html = html.replace(
      /^[ \t]{0,3}(#{1,6})[ \t]+(.+?)[ \t]*#*[ \t]*$/gm,
      (_m, hashes, text) => `<h${hashes.length}>${text}</h${hashes.length}>`
    );

    // Horizontal Rule
    html = html.replace(/^[ \t]{0,3}([-*_])(?:[ \t]*\1){2,}[ \t]*$/gm, "\n<hr>\n");

    // Blockquotes
    html = html.replace(/(?:^[ \t]{0,3}>[ \t]?.*(?:\n|$))+/gm, (match) => {
      const text = match.replace(/^[ \t]{0,3}>[ \t]?/gm, "").trim();
      return `<blockquote>${text}</blockquote>\n\n`;
    });

    html = this.renderTables(html);

    // Lists
    html = this.renderLists(html);

    // Paragraphs
    html = html
      .split(/\n{2,}/)
      .map((block) => {
        const trimmed = block.trim();
        if (!trimmed) return "";
        if (this.isBlockHtml(trimmed)) return trimmed;
        return `<p>${trimmed.replace(/\n/g, "<br>")}</p>`;
      })
      .join("\n");

    // Restore code blocks
    html = html.replace(
      new RegExp(`${INLINE_HTML}(\\d+)${END}`, "g"),
      (_m, i) => inlineHtml[Number(i)] ?? ""
    );
    html = html.replace(
      new RegExp(`${INLINE_CODE}(\\d+)${END}`, "g"),
      (_m, i) => `<code>${inlineCode[Number(i)] ?? ""}</code>`
    );
    html = html.replace(new RegExp(`${FENCED}(\\d+)${END}`, "g"), (_m, i) => {
      const entry = fenced[Number(i)];
      if (!entry) return "";
      const cls = entry.lang ? ` class="language-${entry.lang}"` : "";
      return `<pre><code${cls}>${entry.code}</code></pre>`;
    });

    return this.sanitizer.bypassSecurityTrustHtml(html);
  }

  private applyInline(text: string): string {
    // Bold
    text = text.replace(/\*\*(?=\S)([\s\S]+?)(?<=\S)\*\*/g, "<strong>$1</strong>");
    text = text.replace(
      /(?<![A-Za-z0-9_])__(?=\S)([\s\S]+?)(?<=\S)__(?![A-Za-z0-9_])/g,
      "<strong>$1</strong>"
    );
    // Italic
    text = text.replace(/(?<!\*)\*(?!\*)(?=\S)([^*\n]+?)(?<=\S)\*(?!\*)/g, "<em>$1</em>");
    text = text.replace(
      /(?<![A-Za-z0-9_])_(?!_)(?=\S)([^_\n]+?)(?<=\S)_(?!_)(?![A-Za-z0-9_])/g,
      "<em>$1</em>"
    );
    // Strikethrough
    text = text.replace(/~~(?=\S)([\s\S]+?)(?<=\S)~~/g, "<del>$1</del>");
    return text;
  }

  private isBlockHtml(p: string): boolean {
    if (p.startsWith(FENCED)) return true;
    return /^<(h[1-6]|ul|ol|li|blockquote|hr|table|pre|div)\b/i.test(p);
  }

  private safeUrl(url: string): string {
    return /^\s*(?:javascript|vbscript|data):/i.test(url) ? "#" : url;
  }

  private renderTables(html: string): string {
    return html.replace(
      /^([^\n]*\|[^\n]*)\n([^\n]*-+[^\n]*)\n((?:[^\n]*\|[^\n]*\n?)+)/gm,
      (match, headerLine, separatorLine, bodyLines) => {
        const parseRow = (line: string): string[] =>
          line
            .trim()
            .replace(/^\|/, "")
            .replace(/\|$/, "")
            .split("|")
            .map((c) => c.trim());

        const sepCells = parseRow(separatorLine);
        if (sepCells.length === 0 || !sepCells.every((c) => /^:?-+:?$/.test(c))) {
          return match;
        }

        const headerCells = parseRow(headerLine);
        if (headerCells.length !== sepCells.length) return match;

        const alignments = sepCells.map((cell) => {
          const left = cell.startsWith(":");
          const right = cell.endsWith(":");
          if (left && right) return "center";
          if (right) return "right";
          if (left) return "left";
          return null;
        });

        const renderCell = (tag: "th" | "td", cell: string, i: number): string => {
          const align = alignments[i];
          return align
            ? `<${tag} style="text-align:${align}">${cell}</${tag}>`
            : `<${tag}>${cell}</${tag}>`;
        };

        const headerHtml = headerCells.map((c, i) => renderCell("th", c, i)).join("");

        const rowsHtml = bodyLines
          .trim()
          .split("\n")
          .map((row: string) => {
            const cells = parseRow(row);
            while (cells.length < headerCells.length) cells.push("");
            return `<tr>${cells
              .slice(0, headerCells.length)
              .map((c, i) => renderCell("td", c, i))
              .join("")}</tr>`;
          })
          .join("");

        return `<table><thead><tr>${headerHtml}</tr></thead><tbody>${rowsHtml}</tbody></table>\n\n`;
      }
    );
  }

  private renderLists(html: string): string {
    return html.replace(
      /^[ \t]*(?:[-*+]|\d+\.)[ \t]+[^\n]*(?:\n(?![ \t]*\n)(?:[ \t]+[^\n]+|[ \t]*(?:[-*+]|\d+\.)[ \t]+[^\n]*))*\n?/gm,
      (block) => this.parseListBlock(block.replace(/\n+$/, ""))
    );
  }

  private parseListBlock(block: string): string {
    const items: ListItem[] = [];
    for (const line of block.split("\n")) {
      const m = line.match(/^([ \t]*)(?:([-*+])|(\d+)\.)[ \t]+(.*)$/);
      if (!m) {
        const last = items[items.length - 1];
        if (last && line.trim()) {
          last.content += " " + line.trim();
        }
        continue;
      }
      const indentStr = m[1] ?? "";
      const numMarker = m[3];
      const indent = indentStr.replace(/\t/g, "    ").length;
      const ordered = !!numMarker;
      const start = numMarker ? Number(numMarker) : undefined;
      let content = m[4] ?? "";
      let task: ListItem["task"] = null;
      const t = content.match(/^\[([ xX])\][ \t]+(.*)$/);
      if (t) {
        task = { checked: (t[1] ?? " ").toLowerCase() === "x" };
        content = t[2] ?? "";
      }
      items.push({ indent, ordered, start, task, content });
    }

    if (items.length === 0) return block + "\n\n";

    const renderGroup = (startIdx: number): { html: string; nextIdx: number } => {
      let idx = startIdx;
      const out: string[] = [];
      const first = items[idx];
      if (!first) return { html: "", nextIdx: idx };
      const groupIndent = first.indent;
      const tag = first.ordered ? "ol" : "ul";
      const startAttr =
        first.ordered && first.start !== undefined && first.start !== 1
          ? ` start="${first.start}"`
          : "";

      out.push(`<${tag}${startAttr}>`);

      while (idx < items.length) {
        const it = items[idx];
        if (!it || it.indent < groupIndent) break;
        if (it.indent === groupIndent && it.ordered !== first.ordered) break;

        const taskHtml = it.task
          ? `<input type="checkbox" disabled${it.task.checked ? " checked" : ""}> `
          : "";

        let nested = "";
        const nextItem = items[idx + 1];
        if (nextItem && nextItem.indent > groupIndent) {
          const result = renderGroup(idx + 1);
          nested = result.html;
          idx = result.nextIdx;
        } else {
          idx++;
        }

        const classAttr = it.task ? ' class="task-list-item"' : "";
        out.push(`<li${classAttr}>${taskHtml}${it.content}${nested}</li>`);
      }

      out.push(`</${tag}>`);
      return { html: out.join(""), nextIdx: idx };
    };

    const out: string[] = [];
    let idx = 0;
    const firstItem = items[0];
    if (!firstItem) return "\n\n";
    const baseIndent = firstItem.indent;
    while (idx < items.length) {
      const it = items[idx];
      if (!it || it.indent !== baseIndent) break;
      const result = renderGroup(idx);
      out.push(result.html);
      idx = result.nextIdx;
    }

    return out.join("") + "\n\n";
  }

  private escapeHtml(unsafe: string): string {
    return unsafe
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#039;");
  }
}
