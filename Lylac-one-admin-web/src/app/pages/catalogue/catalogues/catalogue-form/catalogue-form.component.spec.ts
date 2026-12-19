import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { CatalogueFormComponent } from './catalogue-form.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';
import { NbCheckboxModule, NbSelectModule } from '@nebular/theme';

describe('CatalogueFormComponent', () => {
  let component: CatalogueFormComponent;
  let fixture: ComponentFixture<CatalogueFormComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(CatalogueFormComponent, {
      imports: [NbCheckboxModule, NbSelectModule],
    }))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(CatalogueFormComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
