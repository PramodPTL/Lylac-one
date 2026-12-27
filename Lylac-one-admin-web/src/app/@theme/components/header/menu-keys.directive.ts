import { Directive, ElementRef, HostBinding, HostListener } from '@angular/core';
import { NbContextMenuDirective } from '@nebular/theme';

/**
 * Keyboard use of a Nebular context menu, whose entries cannot be focused on their own: opening it
 * with Enter or Space goes to the first entry, the arrows move, Enter chooses, Esc and Tab close it.
 */
@Directive({ selector: '[nbContextMenu][ngxMenuKeys]', standalone: false })
export class MenuKeysDirective {
  @HostBinding('attr.aria-haspopup') readonly popup = 'menu';

  constructor(private host: ElementRef<HTMLElement>, private menu: NbContextMenuDirective) { }

  @HostListener('click', ['$event'])
  opened(event: MouseEvent) {
    // a click made by the keyboard has no click count
    if (event.detail === 0) {
      setTimeout(() => this.enter());
    }
  }

  private enter() {
    const entries = Array.from(document.querySelectorAll<HTMLElement>('nb-context-menu a'));
    entries.forEach((entry, i) => {
      entry.tabIndex = -1;
      entry.addEventListener('keydown', event => {
        const step = event.key === 'ArrowDown' ? 1 : (event.key === 'ArrowUp' ? -1 : 0);
        if (step) {
          entries[(i + step + entries.length) % entries.length].focus();
        } else if (event.key === 'Enter' || event.key === ' ') {
          entry.click();
          this.leave();
        } else if (event.key === 'Escape' || event.key === 'Tab') {
          this.leave();
        } else {
          return;
        }
        event.preventDefault();
      });
    });
    entries[0]?.focus();
  }

  private leave() {
    this.menu.hide();
    this.host.nativeElement.focus();
  }
}
