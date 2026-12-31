import { UntypedFormBuilder } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';
import { of } from 'rxjs';

import { ErpService } from '../../../erp/services/erp.service';
import { ProductService } from '../services/product.service';
import { ProductPharmacyComponent } from './product-pharmacy.component';

describe('ProductPharmacyComponent', () => {
  it('reads once and saves once, both for the store of the product', () => {
    const products = jasmine.createSpyObj<ProductService>('ProductService',
      ['getPharmacyDetails', 'getDrugSchedules', 'savePharmacyDetails']);
    products.getPharmacyDetails.and.returnValue(of({ saved: true }));
    products.getDrugSchedules.and.returnValue(of(['OTC']));
    products.savePharmacyDetails.and.returnValue(of({ saved: true }));
    const erp = jasmine.createSpyObj<ErpService>('ErpService', ['getQuietly']);
    erp.getQuietly.and.returnValue(of(null));
    const page = new ProductPharmacyComponent(products, new UntypedFormBuilder(),
      jasmine.createSpyObj<ToastrService>('ToastrService', ['success', 'error']),
      jasmine.createSpyObj<TranslateService>('TranslateService', ['instant']), erp);
    page.productId = 7;
    page.store = 'city';

    page.ngOnInit();
    page.save();

    expect(products.getPharmacyDetails).toHaveBeenCalledOnceWith(7, 'city');
    expect(products.getDrugSchedules).toHaveBeenCalledOnceWith('city');
    expect(products.savePharmacyDetails).toHaveBeenCalledOnceWith(7, jasmine.any(Object), 'city');
  });
});
