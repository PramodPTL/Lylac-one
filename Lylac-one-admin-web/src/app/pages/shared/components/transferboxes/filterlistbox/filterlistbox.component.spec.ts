import { NO_ERRORS_SCHEMA } from '@angular/core';
import { AdminTestingModule } from '../../../../../testing/admin-testing.module';
import { KeywordsearchPipe } from '../../../../shipping/transferlistbox/pipes/keywordsearch.pipe';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { FilterlistboxComponent } from '../../../../shipping/transferlistbox/filterlistbox/filterlistbox.component';

describe('FilterlistboxComponent', () => {
  let component: FilterlistboxComponent;
  let fixture: ComponentFixture<FilterlistboxComponent>;

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ FilterlistboxComponent, KeywordsearchPipe ],
      schemas: [NO_ERRORS_SCHEMA],
    })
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
