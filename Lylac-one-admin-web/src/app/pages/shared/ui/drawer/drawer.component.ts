import {
  Component, ContentChild, EventEmitter, Input, OnChanges, OnDestroy, Output, TemplateRef, ViewChild, ViewContainerRef,
} from '@angular/core';
import { NbOverlayRef, NbOverlayService, NbPositionBuilderService, NbTemplatePortal } from '@nebular/theme';
import { fromEvent } from 'rxjs';
import { filter, switchMap, take } from 'rxjs/operators';

import { ConfirmService } from '../confirm-dialog/confirm.service';

/**
 * A panel over the right side of the page, for a short task that should not lose the list behind it.
 * The content is one `<ng-template>` inside the element and exists only while the drawer is open.
 * Esc, the backdrop and the close button ask first when `dirty` is set.
 */
@Component({
  selector: 'ngx-drawer',
  template: `
    <ng-template #panel>
      <aside class="ly-drawer" role="dialog" aria-modal="true" [attr.aria-label]="heading"
        cdkTrapFocus cdkTrapFocusAutoCapture>
        <header>
          <h2>{{ heading }}</h2>
          <button type="button" (click)="requestClose()" [attr.aria-label]="'UI.CLOSE' | translate">
            <nb-icon icon="close-outline"></nb-icon>
          </button>
        </header>
        <div class="ly-drawer-body"><ng-container *ngTemplateOutlet="content"></ng-container></div>
      </aside>
    </ng-template>
  `,
  styleUrls: ['./drawer.component.scss'],
  standalone: false,
})
export class DrawerComponent implements OnChanges, OnDestroy {
  @Input() open = false;
  @Input() heading: string;
  /** There is unsaved work inside. */
  @Input() dirty = false;
  @Output() closed = new EventEmitter<void>();

  @ContentChild(TemplateRef) content: TemplateRef<unknown>;
  @ViewChild('panel', { static: true }) panel: TemplateRef<unknown>;

  private overlay: NbOverlayRef;
  private asking = false;

  constructor(
    private overlays: NbOverlayService,
    private positions: NbPositionBuilderService,
    private views: ViewContainerRef,
    private confirm: ConfirmService,
  ) { }

  ngOnChanges() {
    if (this.open && !this.overlay) {
      this.show();
    } else if (!this.open) {
      this.hide();
    }
  }

  ngOnDestroy() {
    this.hide();
  }

  requestClose() {
    if (!this.dirty) {
      this.closed.emit();
      return;
    }
    if (this.asking) {
      return;
    }
    this.asking = true;
    this.confirm.ask({
      heading: 'UI.DISCARD', text: 'UI.DISCARD_TEXT', danger: true,
      confirm: 'UI.DISCARD_CONFIRM', cancel: 'UI.KEEP_EDITING',
    }).subscribe(discard => {
      this.asking = false;
      if (discard) {
        this.closed.emit();
      }
    });
  }

  private show() {
    this.overlay = this.overlays.create({
      positionStrategy: this.positions.global().top('0').right('0'),
      hasBackdrop: true,
      height: '100%',
      maxWidth: '100vw',
    });
    this.overlay.backdropClick().subscribe(() => this.requestClose());
    // Nebular's dialogs close when Esc is released, so the question must not open before that,
    // and an Esc that answers the question must not ask it again
    this.overlay.keydownEvents().pipe(
      filter(event => event.key === 'Escape' && !this.asking),
      switchMap(() => fromEvent(document, 'keyup').pipe(take(1))),
    ).subscribe(() => this.requestClose());
    this.overlay.attach(new NbTemplatePortal(this.panel, this.views));
  }

  private hide() {
    this.overlay?.dispose();
    this.overlay = null;
  }
}
