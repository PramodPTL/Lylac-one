import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { InventoryCreationComponent } from './inventory-creation.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../../testing/admin-testing';

describe('InventoryCreationComponent', () => {
  let component: InventoryCreationComponent;
  let fixture: ComponentFixture<InventoryCreationComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(InventoryCreationComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(InventoryCreationComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
