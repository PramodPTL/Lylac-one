import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { BrandCreationComponent } from './brand-creation.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('BrandCreationComponent', () => {
  let component: BrandCreationComponent;
  let fixture: ComponentFixture<BrandCreationComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(BrandCreationComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(BrandCreationComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
