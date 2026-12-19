import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { TransferlistboxComponent } from './transferlistbox.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';

describe('TransferlistboxComponent', () => {
  let component: TransferlistboxComponent;
  let fixture: ComponentFixture<TransferlistboxComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(TransferlistboxComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(TransferlistboxComponent);
    component = fixture.componentInstance;
    component.code = 'countryCode';
    component.label = 'name';
    component.leftAreaList = [];
    component.rightAreaList = [];
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
