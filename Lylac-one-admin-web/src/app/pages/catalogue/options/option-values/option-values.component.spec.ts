import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { OptionValuesComponent } from './option-values.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('OptionValuesComponent', () => {
  let component: OptionValuesComponent;
  let fixture: ComponentFixture<OptionValuesComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(OptionValuesComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(OptionValuesComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
