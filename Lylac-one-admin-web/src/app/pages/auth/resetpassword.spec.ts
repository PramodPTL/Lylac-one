import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute } from '@angular/router';
import { of } from 'rxjs';

import { environment } from '../../../environments/environment';
import { adminTestingModule } from '../../../testing/admin-testing';
import { ResetPasswordComponent } from './resetpassword/reset.component';

describe('ResetPasswordComponent', () => {
  it('checks and resets the token in the store named by the emailed link', () => {
    TestBed.configureTestingModule(adminTestingModule(ResetPasswordComponent, {
      providers: [{ provide: ActivatedRoute, useValue: { params: of({ store: 'STORE_A', token: 'abc' }) } }],
    }));
    const component = TestBed.createComponent(ResetPasswordComponent).componentInstance;
    const backend = TestBed.inject(HttpTestingController);

    component.ngOnInit();
    backend.expectOne(`${environment.apiUrl}/v1/user/STORE_A/reset/abc`);
    component.onClickSubmit();
    backend.expectOne(`${environment.apiUrl}/v1/user/STORE_A/password/abc`);
  });
});
