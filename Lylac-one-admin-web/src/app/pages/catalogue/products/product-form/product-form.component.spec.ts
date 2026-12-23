import { UntypedFormBuilder } from '@angular/forms';

import { ProductFormComponent } from './product-form.component';

describe('ProductFormComponent', () => {
  it('starts a new product as visible', () => {
    const component = Object.create(ProductFormComponent.prototype);
    component.fb = new UntypedFormBuilder();
    component.createForm();
    expect(component.form.value.visible).toBeTrue();
  });

  it('accepts a SKU with a hyphen or underscore, and refuses spaces and symbols', () => {
    const component = Object.create(ProductFormComponent.prototype);
    component.fb = new UntypedFormBuilder();
    component.createForm();
    const sku = component.form.get('sku');
    for (const [value, valid] of [['PCM-500_A', true], ['PCM 500', false], ['PCM/500', false]] as const) {
      sku.setValue(value);
      expect(sku.valid).withContext(value).toBe(valid);
    }
  });
});
