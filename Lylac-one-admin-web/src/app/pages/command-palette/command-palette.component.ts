import { Component, Input, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { NbDialogRef } from '@nebular/theme';
import { TranslateService } from '@ngx-translate/core';

import { matching, PaletteEntry, searches } from './palette-entries';

/** Ctrl+K: go to a page of the menu, or look something up in orders and products, by typing. */
@Component({
  selector: 'ngx-command-palette',
  templateUrl: './command-palette.component.html',
  styleUrls: ['./command-palette.component.scss'],
  standalone: false,
})
export class CommandPaletteComponent implements OnInit {
  @Input() entries: PaletteEntry[] = [];

  shown: PaletteEntry[] = [];
  /** Index of the entry that Enter opens. */
  current = 0;

  constructor(
    public ref: NbDialogRef<CommandPaletteComponent>,
    private router: Router,
    private translate: TranslateService,
  ) { }

  ngOnInit() {
    this.shown = this.entries;
  }

  type(text: string) {
    this.current = 0;
    this.shown = !text.trim() ? this.entries : [
      ...matching(this.entries, text),
      ...searches(this.entries, text, (key, params) => this.translate.instant(key, params)),
    ];
  }

  press(event: KeyboardEvent) {
    const step = event.key === 'ArrowDown' ? 1 : (event.key === 'ArrowUp' ? -1 : 0);
    if (step && this.shown.length) {
      this.current = (this.current + step + this.shown.length) % this.shown.length;
      document.getElementById(`ly-palette-${this.current}`)?.scrollIntoView({ block: 'nearest' });
      event.preventDefault();
    } else if (event.key === 'Enter' && this.shown[this.current]) {
      this.open(this.shown[this.current]);
      event.preventDefault();
    }
  }

  open(entry: PaletteEntry) {
    this.ref.close();
    this.router.navigate([entry.link], { queryParams: entry.params });
  }
}
