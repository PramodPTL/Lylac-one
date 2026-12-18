import { NO_ERRORS_SCHEMA } from '@angular/core';
import { AdminTestingModule } from '../../../testing/admin-testing.module';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { TransferlistboxComponent } from './transferlistbox.component';

describe('TransferlistboxComponent', () => {
  let component: TransferlistboxComponent;
  let fixture: ComponentFixture<TransferlistboxComponent>;

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ TransferlistboxComponent ],
      schemas: [NO_ERRORS_SCHEMA],
    })
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(TransferlistboxComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
