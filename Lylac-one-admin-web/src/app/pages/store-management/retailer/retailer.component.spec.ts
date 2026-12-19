import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { RetailerComponent } from './retailer.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';

describe('RetailerComponent', () => {
  let component: RetailerComponent;
  let fixture: ComponentFixture<RetailerComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(RetailerComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(RetailerComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
