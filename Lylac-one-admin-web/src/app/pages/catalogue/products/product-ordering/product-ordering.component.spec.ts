import { NO_ERRORS_SCHEMA } from '@angular/core';
import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { ProductOrderingComponent } from './product-ordering.component';

describe('ProductOrderingComponent', () => {
  let component: ProductOrderingComponent;
  let fixture: ComponentFixture<ProductOrderingComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ ProductOrderingComponent ],
      schemas: [NO_ERRORS_SCHEMA],
    })
    .compileComponents();
  });

  beforeEach(() => {
    fixture = TestBed.createComponent(ProductOrderingComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
