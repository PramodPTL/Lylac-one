import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ProductOrderingComponent } from './product-ordering.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('ProductOrderingComponent', () => {
  let component: ProductOrderingComponent;
  let fixture: ComponentFixture<ProductOrderingComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(async () => {
    await TestBed.configureTestingModule(adminTestingModule(ProductOrderingComponent))
    .compileComponents();
  });

  beforeEach(() => {
    fixture = TestBed.createComponent(ProductOrderingComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
