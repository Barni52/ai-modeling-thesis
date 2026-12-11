import { inject, Injectable } from "@angular/core";
import { DialogRef } from "@merlin-ng-libs/sdk/dialog";
import { AiChangesDialogComponent } from "@mm/features/ai/components/ai-changes-dialog/ai-changes-dialog.component";
import { AiChangesDialogData } from "@mm/features/ai/types/dialog-data.types";
import { DialogBaseService } from "@mm/shared/dialog/dialog-base.service";
import { DialogResult } from "@mm/shared/dialog/dialog-controller/dialog-result";
import { Observable } from "rxjs";

const AI_CHANGES_DIALOG_ID = "DIALOG_AI_CHANGES";

@Injectable({
  providedIn: "root",
})
export class AiChangesDialogService {
  private readonly dialog = inject(DialogBaseService);

  openDialog(data: AiChangesDialogData): Observable<DialogResult<void> | undefined> {
    const dialogRef: DialogRef<AiChangesDialogComponent, DialogResult<void>> =
      this.dialog.openDialog(AI_CHANGES_DIALOG_ID, AiChangesDialogComponent, {
        data,
        width: "70vw",
        height: "85vh",
        disableClose: false,
      });
    return dialogRef.afterClosed();
  }

  closeDialog(): void {
    this.dialog.closeDialog(AI_CHANGES_DIALOG_ID);
  }
}
