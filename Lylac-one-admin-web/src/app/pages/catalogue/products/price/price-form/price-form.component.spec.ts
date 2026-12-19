import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { PriceFormComponent } from './price-form.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../../testing/admin-testing';
import { NbCheckboxModule, NbRadioModule, NbSelectModule } from '@nebular/theme';

describe('PriceFormComponent', () => {
  let component: PriceFormComponent;
  let fixture: ComponentFixture<PriceFormComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(PriceFormComponent, {
      imports: [NbCheckboxModule, NbRadioModule, NbSelectModule],
    }))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(PriceFormComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
