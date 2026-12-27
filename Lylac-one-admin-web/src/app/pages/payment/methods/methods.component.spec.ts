import { TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { PaymentService } from '../services/payment.service';
import { PaymentMethodsComponent } from './methods.component';

describe('PaymentMethodsComponent', () => {
  const open = (answer: any) => {
    signInTestAdmin({ isAdmin: true });
    TestBed.configureTestingModule(adminTestingModule(PaymentMethodsComponent, {
      imports: [RouterModule],
      providers: [{ provide: PaymentService, useValue: { getPaymentModules: () => answer } }],
    }));
    const fixture = TestBed.createComponent(PaymentMethodsComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('offers to set up only the methods this admin has a form for', () => {
    const page = open(of([
      { code: 'cod', active: true, configured: true }, { code: 'unknown', active: false, configured: false },
    ]));

    const links = [...page.querySelectorAll('li a')].map(a => a.getAttribute('href'));
    expect(links).toEqual(['/pages/payment/configure/cod']);
    expect(page.textContent).toContain('PAYMENT.NO_FORM');
  });

  it('shows an error instead of an empty list after a failure', () => {
    const page = open(throwError(() => ({ status: 500 })));

    expect(page.querySelector('ngx-error-state')).not.toBeNull();
    expect(page.querySelector('ngx-empty-state')).toBeNull();
  });
});
