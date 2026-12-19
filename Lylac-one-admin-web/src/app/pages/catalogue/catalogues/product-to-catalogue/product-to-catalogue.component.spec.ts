import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { ProductToCatalogueComponent } from './product-to-catalogue.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('ProductToCatalogueComponent', () => {
  let component: ProductToCatalogueComponent;
  let fixture: ComponentFixture<ProductToCatalogueComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(ProductToCatalogueComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(ProductToCatalogueComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
