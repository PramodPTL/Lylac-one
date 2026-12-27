import { Component } from '@angular/core';

import { ROLE_AREAS, ROLES } from '../roles';

/** Which role may change what: for reading only, kept by hand beside the API's own rules. */
@Component({
  selector: 'ngx-role-matrix',
  template: `
    <details>
      <summary>{{ 'ROLES.MATRIX' | translate }}</summary>
      <p>{{ 'ROLES.MATRIX_TEXT' | translate }}</p>
      <div class="ly-scroll" tabindex="0" role="region" [attr.aria-label]="'ROLES.MATRIX' | translate">
        <table>
          <thead>
            <tr>
              <th scope="col">{{ 'ROLES.AREA' | translate }}</th>
              <th *ngFor="let role of roles" scope="col">{{ 'ROLES.' + role | translate }}</th>
            </tr>
          </thead>
          <tbody>
            <tr *ngFor="let area of areas">
              <th scope="row">{{ 'ROLES.AREA_' + area.key | translate }}</th>
              <td *ngFor="let role of roles" [class.ly-yes]="area.roles.includes(role)">
                <span aria-hidden="true">{{ area.roles.includes(role) ? '✓' : '–' }}</span>
                <span class="ly-sr">{{ (area.roles.includes(role) ? 'UI.YES' : 'UI.NO') | translate }}</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </details>
  `,
  styleUrls: ['./role-matrix.component.scss'],
  standalone: false,
})
export class RoleMatrixComponent {
  readonly roles = ROLES;
  readonly areas = ROLE_AREAS;
}
