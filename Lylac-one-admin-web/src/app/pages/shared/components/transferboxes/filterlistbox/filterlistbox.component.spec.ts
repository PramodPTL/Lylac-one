import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { FilterlistboxComponent } from '../../../../shipping/transferlistbox/filterlistbox/filterlistbox.component';
import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../../testing/admin-testing';
import { KeywordsearchPipe } from '../../../../shipping/transferlistbox/pipes/keywordsearch.pipe';

describe('FilterlistboxComponent', () => {
  let component: FilterlistboxComponent;
  let fixture: ComponentFixture<FilterlistboxComponent>;

  beforeEach(() => signInTestAdmin());
  afterEach(() => signOutTestAdmin());

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule(adminTestingModule(FilterlistboxComponent, { declarations: [KeywordsearchPipe] }))
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(FilterlistboxComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
