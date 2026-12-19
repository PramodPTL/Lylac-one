import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { OptionsValuesListComponent } from './options-values-list.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('OptionsValuesListComponent', () => {
  let component: OptionsValuesListComponent;
  let fixture: ComponentFixture<OptionsValuesListComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(OptionsValuesListComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(OptionsValuesListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
