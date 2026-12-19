import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { OptionValueImageComponent } from './option-value-image.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('OptionValueImageComponent', () => {
  let component: OptionValueImageComponent;
  let fixture: ComponentFixture<OptionValueImageComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(OptionValueImageComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(OptionValueImageComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
