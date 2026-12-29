import { Component } from '@angular/core';

@Component({
    selector: 'ngx-footer',
    styleUrls: ['./footer.component.scss'],
    template: `
    <span class="created-by">© {{currentYear}} Lylac-One</span>
  `,
    standalone: false,
})
export class FooterComponent {
  currentYear = new Date().getFullYear();
}
