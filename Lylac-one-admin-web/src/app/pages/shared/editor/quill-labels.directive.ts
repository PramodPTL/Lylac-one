import { Directive, OnDestroy, OnInit } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { QuillEditorComponent } from 'ngx-quill';
import { Subscription } from 'rxjs';

const PICKERS = ['font', 'size', 'color', 'background', 'header', 'align'];

/** Names the text area and the drop-downs of every rich text editor, which Quill leaves unnamed. */
// eslint-disable-next-line @angular-eslint/directive-selector
@Directive({ selector: 'quill-editor', standalone: false })
export class QuillLabelsDirective implements OnInit, OnDestroy {
  private sub: Subscription;

  constructor(private editor: QuillEditorComponent, private translate: TranslateService) { }

  ngOnInit() {
    this.sub = this.editor.onEditorCreated.subscribe(quill => {
      quill.root.setAttribute('role', 'textbox');
      quill.root.setAttribute('aria-multiline', 'true');
      quill.root.setAttribute('aria-label', this.translate.instant('EDITOR.TEXT'));
      const toolbar: HTMLElement = (quill.getModule('toolbar') as any)?.container;
      PICKERS.forEach(name => toolbar?.querySelectorAll(`.ql-${name} > .ql-picker-label`).forEach(label =>
        label.setAttribute('aria-label', this.translate.instant('EDITOR.' + name.toUpperCase()))));
    });
  }

  ngOnDestroy() {
    this.sub.unsubscribe();
  }
}
