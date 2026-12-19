import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { OptionsComponent } from './options.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';

describe('OptionsComponent', () => {
  let component: OptionsComponent;
  let fixture: ComponentFixture<OptionsComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(OptionsComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(OptionsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
