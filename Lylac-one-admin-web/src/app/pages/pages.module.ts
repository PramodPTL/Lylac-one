import { NgModule } from '@angular/core';

import { CommandPaletteComponent } from './command-palette/command-palette.component';
import { PagesComponent } from './pages.component';
import { PagesRoutingModule } from './pages-routing.module';
import { SharedModule } from './shared/shared.module';

@NgModule({
  imports: [
    PagesRoutingModule,
    SharedModule,
  ],
  declarations: [
    CommandPaletteComponent,
    PagesComponent,
  ],
})
export class PagesModule {
}
