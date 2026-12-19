import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { AttributeFormComponent } from './attribute-form.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../../testing/admin-testing';
import { NbCheckboxModule, NbDialogRef, NbSelectModule } from '@nebular/theme';

describe('AttributeFormComponent', () => {
  let component: AttributeFormComponent;
  let fixture: ComponentFixture<AttributeFormComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(AttributeFormComponent, {
      imports: [NbCheckboxModule, NbSelectModule],
      providers: [{ provide: NbDialogRef, useValue: jasmine.createSpyObj('NbDialogRef', ['close']) }],
    }))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(AttributeFormComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
