import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { ProductsGroupsListComponent } from './products-groups-list.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('ProductsGroupsListComponent', () => {
  let component: ProductsGroupsListComponent;
  let fixture: ComponentFixture<ProductsGroupsListComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(ProductsGroupsListComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(ProductsGroupsListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
