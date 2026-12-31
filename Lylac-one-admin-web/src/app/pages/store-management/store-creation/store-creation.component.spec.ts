import { Router } from '@angular/router';
import { of } from 'rxjs';

import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { StoreCreationComponent } from './store-creation.component';

describe('StoreCreationComponent', () => {
  const create = (answer: boolean) => {
    const router = jasmine.createSpyObj<Router>('Router', ['navigate']);
    const confirm = jasmine.createSpyObj<ConfirmService>('ConfirmService', ['ask']);
    confirm.ask.and.returnValue(of(answer));
    new StoreCreationComponent(router, confirm).open('city');
    return router;
  };

  it('offers to make the owner of the new store', () => {
    expect(create(true).navigate)
      .toHaveBeenCalledOnceWith(['/pages/user-management/create-user'], { queryParams: { store: 'city' } });
  });

  it('opens the new store when the owner is made later', () => {
    expect(create(false).navigate).toHaveBeenCalledOnceWith(['/pages/store-management/store', 'city']);
  });
});
