import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { CataloguesListComponent } from './catalogues-list.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';

describe('CataloguesListComponent', () => {
  let component: CataloguesListComponent;
  let fixture: ComponentFixture<CataloguesListComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(CataloguesListComponent))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(CataloguesListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
