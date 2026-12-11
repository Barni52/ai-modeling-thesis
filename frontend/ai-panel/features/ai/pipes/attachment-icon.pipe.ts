import { Pipe, PipeTransform } from "@angular/core";
import {
  ATTACHMENT_ICON_BY_EXTENSION,
  FALLBACK_ATTACHMENT_ICON,
} from "@mm/features/ai/types/attachment.constants";

@Pipe({
  name: "attachmentIcon",
})
export class AttachmentIconPipe implements PipeTransform {
  transform(filename: string | null | undefined): string {
    if (!filename) {
      return FALLBACK_ATTACHMENT_ICON;
    }
    const dot = filename.lastIndexOf(".");
    if (dot < 0 || dot === filename.length - 1) {
      return FALLBACK_ATTACHMENT_ICON;
    }
    const extension = filename.slice(dot + 1).toLowerCase();
    return ATTACHMENT_ICON_BY_EXTENSION[extension] ?? FALLBACK_ATTACHMENT_ICON;
  }
}
