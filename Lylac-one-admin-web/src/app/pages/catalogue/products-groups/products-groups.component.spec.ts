import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { ProductsGroupsComponent } from './products-groups.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';

describe('ProductsGroupsComponent', () => {
  let component: ProductsGroupsComponent;
  let fixture: ComponentFixture<ProductsGroupsComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(ProductsGroupsComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(ProductsGroupsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
