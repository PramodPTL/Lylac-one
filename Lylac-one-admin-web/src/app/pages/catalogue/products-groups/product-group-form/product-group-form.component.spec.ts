import { NO_ERRORS_SCHEMA } from '@angular/core';
import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { ProductGroupFormComponent } from './product-group-form.component';

describe('ProductGroupFormComponent', () => {
  let component: ProductGroupFormComponent;
  let fixture: ComponentFixture<ProductGroupFormComponent>;

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ ProductGroupFormComponent ],
      schemas: [NO_ERRORS_SCHEMA],
    })
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(ProductGroupFormComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
