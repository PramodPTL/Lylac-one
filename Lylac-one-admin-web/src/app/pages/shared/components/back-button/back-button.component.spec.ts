import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { BackButtonComponent } from './back-button.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('BackButtonComponent', () => {
  let component: BackButtonComponent;
  let fixture: ComponentFixture<BackButtonComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(BackButtonComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(BackButtonComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
