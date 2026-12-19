import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { ProductAttributesComponent } from './product-attributes.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../../testing/admin-testing';
import { ProductService } from '../../services/product.service';

describe('ProductAttributesComponent', () => {
  let component: ProductAttributesComponent;
  let fixture: ComponentFixture<ProductAttributesComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(ProductAttributesComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    // the product id is read from the browser URL, which a test does not have
    spyOn(ProductService.prototype, 'getProductIdRoute').and.returnValue('1');
    fixture = TestBed.createComponent(ProductAttributesComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
