import { TestBed } from '@angular/core/testing';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule } from '../../../../testing/admin-testing';
import { OrdersService } from '../services/orders.service';
import { OrderEditComponent } from './order-edit.component';

describe('OrderEditComponent', () => {
  const billing = {
    firstName: 'Asha', lastName: 'Rao', phone: '9812345673', address: '7 Lake Road', city: 'Jodhpur',
    postalCode: '342001', country: 'IN', zone: null, stateProvince: 'Marwar',
  };
  const open = (order: any, update = of(null as any)) => {
    const orders = jasmine.createSpyObj('OrdersService', {
      getCountry: of([{ code: 'IN', name: 'India' }]),
      getZones: of([{ code: 'Rajasthan', name: 'Rajasthan' }]),
      updateOrder: update,
    });
    TestBed.configureTestingModule(adminTestingModule(OrderEditComponent, {
      providers: [
        { provide: OrdersService, useValue: orders },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success']) },
      ],
    }));
    const fixture = TestBed.createComponent(OrderEditComponent);
    fixture.componentInstance.order = { id: 42, customer: { emailAddress: 'asha@mail.test' }, billing, ...order };
    fixture.detectChanges();
    return { orders, edit: fixture.componentInstance };
  };

  it('keeps a typed state and an empty delivery address when something else changes', () => {
    const { orders, edit } = open({ delivery: null });
    let saved = false;
    edit.saved.subscribe(() => saved = true);
    edit.form.get('billing.city').setValue('Pali');
    edit.save();

    const [id, body] = orders.updateOrder.calls.mostRecent().args;
    expect(id).toBe(42);
    expect(body.emailAddress).toBe('asha@mail.test');
    expect(body.billing).toEqual(jasmine.objectContaining({ city: 'Pali', zone: null, bilstateOther: 'Marwar' }));
    expect(body.delivery).toEqual({});
    expect(saved).toBeTrue();
  });

  it('sends a listed state instead of the typed one', () => {
    const { orders, edit } = open({ delivery: billing });
    edit.form.get('delivery.zone').setValue('Rajasthan');
    edit.save();
    expect(orders.updateOrder.calls.mostRecent().args[1].delivery)
      .toEqual(jasmine.objectContaining({ zone: 'Rajasthan', bilstateOther: null }));
  });

  it('does not send an incomplete form', () => {
    const { orders, edit } = open({ delivery: null });
    edit.form.get('billing.phone').setValue('123');
    edit.save();
    expect(orders.updateOrder).not.toHaveBeenCalled();
    expect(edit.missing('billing', 'phone')).toBeTrue();
  });

  it('stays open with the typed values when saving fails', () => {
    const { edit } = open({ delivery: null }, throwError(() => ({ status: 500 })));
    let saved = false;
    edit.saved.subscribe(() => saved = true);
    edit.form.get('billing.city').setValue('Pali');
    edit.save();
    expect([saved, edit.saving, edit.form.value.billing.city]).toEqual([false, false, 'Pali']);
  });
});
