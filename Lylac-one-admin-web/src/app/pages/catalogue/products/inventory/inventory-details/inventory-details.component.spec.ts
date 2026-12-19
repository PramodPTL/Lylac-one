import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { InventoryDetailsComponent } from './inventory-details.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../../testing/admin-testing';

describe('InventoryDetailsComponent', () => {
  let component: InventoryDetailsComponent;
  let fixture: ComponentFixture<InventoryDetailsComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(InventoryDetailsComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(InventoryDetailsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
