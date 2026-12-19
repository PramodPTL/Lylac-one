import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { RetailerStoresComponent } from './retailer-stores.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';

describe('RetailerStoresComponent', () => {
  let component: RetailerStoresComponent;
  let fixture: ComponentFixture<RetailerStoresComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(RetailerStoresComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(RetailerStoresComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
