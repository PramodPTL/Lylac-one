import { NO_ERRORS_SCHEMA } from '@angular/core';
import { AdminTestingModule } from '../../../../../testing/admin-testing.module';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { ProductAttributesComponent } from './product-attributes.component';

describe('ProductAttributesComponent', () => {
  let component: ProductAttributesComponent;
  let fixture: ComponentFixture<ProductAttributesComponent>;

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ ProductAttributesComponent ],
      schemas: [NO_ERRORS_SCHEMA],
    })
    .compileComponents();
  }));

  beforeEach(() => {
    fixture = TestBed.createComponent(ProductAttributesComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
