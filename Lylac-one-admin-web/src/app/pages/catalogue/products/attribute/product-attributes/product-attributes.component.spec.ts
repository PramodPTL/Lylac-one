import { NO_ERRORS_SCHEMA } from '@angular/core';
import { AdminTestingModule } from '../../../../../testing/admin-testing.module';
import { ComponentFixture, TestBed, waitForAsync } from '@angular/core/testing';

import { ProductAttributesComponent } from './product-attributes.component';
import { ConfirmService } from '../../../../shared/ui/confirm-dialog/confirm.service';
import { ProductService } from '../../services/product.service';

describe('ProductAttributesComponent', () => {
  let component: ProductAttributesComponent;
  let fixture: ComponentFixture<ProductAttributesComponent>;

  beforeEach(waitForAsync(() => {
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [ ProductAttributesComponent ],
      providers: [{ provide: ConfirmService, useValue: {} }],
      schemas: [NO_ERRORS_SCHEMA],
    })
    .compileComponents();
  }));

  let tabs: HTMLElement;

  beforeEach(() => {
    // The screen reads the product id from the URL and scrolls to the product tabs around it.
    spyOn(TestBed.inject(ProductService), 'getProductIdRoute').and.returnValue('1');
    tabs = document.createElement('div');
    tabs.id = 'tabs';
    document.body.appendChild(tabs);
    fixture = TestBed.createComponent(ProductAttributesComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => tabs.remove());

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
