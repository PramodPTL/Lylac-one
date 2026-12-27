import { Injectable } from '@angular/core';
import { NbDialogService } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';

import { ConfirmDialogComponent } from './confirm-dialog.component';

export interface ConfirmQuestion {
  /** Translation keys. The heading names the record, the text says what will happen. */
  heading: string;
  text: string;
  confirm: string;
  cancel?: string;
  params?: Record<string, any>;
  danger?: boolean;
}

/** Provided by SharedUiModule, because Nebular's dialog service lives in the feature modules. */
@Injectable()
export class ConfirmService {
  constructor(private dialogs: NbDialogService, private translate: TranslateService) { }

  /** Emits once: true only when the action button was pressed. */
  ask(question: ConfirmQuestion): Observable<boolean> {
    const say = (key?: string) => key ? this.translate.instant(key, question.params) : undefined;
    return this.dialogs.open(ConfirmDialogComponent, {
      context: {
        heading: say(question.heading),
        text: say(question.text),
        confirmLabel: say(question.confirm),
        cancelLabel: say(question.cancel),
        danger: !!question.danger,
      },
    }).onClose.pipe(map(answer => answer === true));
  }
}
