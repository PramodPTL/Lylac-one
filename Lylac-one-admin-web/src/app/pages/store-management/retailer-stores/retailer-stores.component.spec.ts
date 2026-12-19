import { NO_ERRORS_SCHEMA } from '@angular/core';
import { AdminTestingModule } from '../../../testing/admin-testing.module';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { RetailerStoresComponent } from './retailer-stores.component';

describe('RetailerStoresComponent', () => {
  let component: RetailerStoresComponent;
  let fixture: ComponentFixture<RetailerStoresComponent>;

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ RetailerStoresComponent ],
      schemas: [NO_ERRORS_SCHEMA],
    })
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(RetailerStoresComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
