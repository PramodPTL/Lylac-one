import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { ManageInventoryComponent } from './manage-inventory.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../../testing/admin-testing';

describe('ManageInventoryComponent', () => {
  let component: ManageInventoryComponent;
  let fixture: ComponentFixture<ManageInventoryComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(ManageInventoryComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(ManageInventoryComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
