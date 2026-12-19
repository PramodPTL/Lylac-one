import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { BrandsComponent } from './brands.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';

describe('BrandsComponent', () => {
  let component: BrandsComponent;
  let fixture: ComponentFixture<BrandsComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(BrandsComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(BrandsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
