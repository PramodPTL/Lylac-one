import { UntypedFormBuilder } from '@angular/forms';

import { UserFormComponent } from './user-form.component';

describe('UserFormComponent', () => {
  it('starts a new user as active', () => {
    const component = Object.create(UserFormComponent.prototype);
    component.fb = new UntypedFormBuilder();
    component.createForm();
    expect(component.form.value.active).toBeTrue();
  });
});
