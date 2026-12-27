import { Component, OnDestroy, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { Subscription } from 'rxjs';

import { ErpContext, ErpService } from './services/erp.service';

/** ERP workspace shell (plan V1.11): title and branch switcher. Navigation is the ERP's own side menu (erp-menu.ts). */
@Component({
  selector: 'ngx-erp',
  templateUrl: './erp.component.html',
  styleUrls: ['./erp.component.scss'],
  standalone: false,
})
export class ErpComponent implements OnInit, OnDestroy {
  context: ErpContext;
  loading = true;
  failed = false;
  private contextSub: Subscription;

  constructor(public erp: ErpService, private router: Router) { }

  ngOnInit() {
    // Screens inside reload the context too (activation does), so the header follows the shared copy.
    this.contextSub = this.erp.context$.subscribe(c => this.context = c);
    this.reload();
  }

  ngOnDestroy() {
    this.contextSub?.unsubscribe();
  }

  reload() {
    this.loading = true;
    this.erp.loadContext().subscribe({
      next: () => {
 this.loading = false; this.failed = false;
},
      error: () => {
 this.loading = false; this.failed = true;
},
    });
  }

  changeBranch(branchId: number) {
    this.erp.selectBranch(branchId);
    this.reload();
    this.router.navigate(['/pages/erp/dashboard']);
  }
}
