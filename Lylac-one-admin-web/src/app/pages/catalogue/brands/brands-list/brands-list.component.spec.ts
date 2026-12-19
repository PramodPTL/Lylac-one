import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { BrandsListComponent } from './brands-list.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('BrandsListComponent', () => {
  let component: BrandsListComponent;
  let fixture: ComponentFixture<BrandsListComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(BrandsListComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(BrandsListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
