import { NO_ERRORS_SCHEMA } from '@angular/core';
import { AdminTestingModule } from '../../../testing/admin-testing.module';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { RetailerListComponent } from './retailer-list.component';

describe('RetailerListComponent', () => {
  let component: RetailerListComponent;
  let fixture: ComponentFixture<RetailerListComponent>;

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ RetailerListComponent ],
      schemas: [NO_ERRORS_SCHEMA],
    })
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(RetailerListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
