import { NgModule } from '@angular/core';
import { NbButtonModule, NbIconModule } from '@nebular/theme';

import { SharedModule } from '../shared/shared.module';
import { HomeRoutingModule } from './home-routing.module';
import { HomeComponent } from './home.component';
import { SetupChecklistComponent } from './setup-checklist/setup-checklist.component';

@NgModule({
  declarations: [HomeComponent, SetupChecklistComponent],
  imports: [SharedModule, HomeRoutingModule, NbButtonModule, NbIconModule],
})
export class HomeModule { }
