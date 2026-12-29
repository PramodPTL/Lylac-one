import { Component } from '@angular/core';

import { THEMES, ThemeService } from '../../../pages/shared/services/theme.service';

/** The theme button of the header and its menu. */
@Component({
  selector: 'ngx-theme-menu',
  templateUrl: './theme-menu.component.html',
  styleUrls: ['./theme-menu.component.scss'],
  standalone: false,
})
export class ThemeMenuComponent {
  readonly themes = THEMES;

  constructor(public theme: ThemeService) { }
}
