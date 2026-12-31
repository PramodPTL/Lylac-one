import { ChangeDetectorRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { ToastrService } from 'ngx-toastr';
import { of, Subject, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';
import { ManufactureService } from '../../../shared/services/manufacture.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog/confirm.service';
import { SharedUiModule } from '../../../shared/ui/shared-ui.module';
import { CategoryService } from '../../categories/services/category.service';
import { ProductEditorComponent } from '../product-editor/product-editor.component';
import { ProductService } from '../services/product.service';
import { ProductsListComponent } from './products-list.component';

const DOLO = () => ({
  id: 5, sku: 'DOLO650', quantity: 3, available: true, description: { name: 'Dolo 650' }, finalPrice: '₹30.00',
  manufacturer: { description: { name: 'Micro Labs' } },
});
const URL = '/pages/catalogue/products/products-list';

describe('ProductsListComponent', () => {
  let products: jasmine.SpyObj<ProductService>;
  let ask: jasmine.Spy;

  const open = async (query = '', roles: Record<string, boolean> = { isAdmin: true }) => {
    signInTestAdmin(roles);
    products = jasmine.createSpyObj('ProductService', ['getListOfProducts', 'changeInList', 'deleteProduct']);
    products.getListOfProducts.and.callFake((params: any) =>
      of(params.name === 'DOLO6' ? { recordsTotal: 0, products: [] } : { recordsTotal: 41, products: [DOLO()] }));
    ask = jasmine.createSpy('ask').and.returnValue(of(true));
    TestBed.configureTestingModule(adminTestingModule(ProductsListComponent, {
      imports: [SharedUiModule],
      providers: [
        provideRouter([{ path: 'pages/catalogue/products/products-list', component: ProductsListComponent }]),
        { provide: ProductService, useValue: products },
        { provide: ConfirmService, useValue: { ask } },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'warning']) },
        {
          provide: CategoryService, useValue: {
            getListOfCategories: () =>
              of({ categories: [{ id: 1, code: 'fever', children: [{ id: 4, code: 'syrups' }] }] }),
          },
        },
        { provide: ManufactureService, useValue: { getManufacturers: () => throwError(() => ({ status: 500 })) } },
      ],
    }));
    const harness = await RouterTestingHarness.create(URL + query);
    const page = harness.routeDebugElement.componentInstance as ProductsListComponent;
    const render = () => {
      harness.routeDebugElement.injector.get(ChangeDetectorRef).markForCheck();
      harness.detectChanges();
      return harness.routeNativeElement;
    };
    return { harness, page, render };
  };
  const lastQuery = () => products.getListOfProducts.calls.mostRecent().args[0] as any;

  afterEach(() => {
    TestBed.resetTestingModule();
    signOutTestAdmin();
  });

  it('asks the server with the filters of the address', async () => {
    const { page, render } = await open('?category=4&shown=false&page=3');
    expect(lastQuery()).toEqual(jasmine.objectContaining(
      { store: 'TEST_STORE', categoryIds: '4', available: 'false', page: 2, sort: 'NEWEST' }));
    expect(render().textContent).toContain('Dolo 650');
    expect(render().textContent).toContain('Micro Labs');
    // the brand filter could not be read, so it is left out
    expect(page.selects.map(select => select.key)).toEqual(['category', 'shown']);
    expect(page.selects[0].options.map(option => option.label)).toEqual(['fever', '– syrups']);
  });

  it('tries the SKU when no name matches', async () => {
    const { page } = await open('?q=DOLO6');
    expect(products.getListOfProducts).toHaveBeenCalledTimes(2);
    expect(lastQuery().sku).toBe('DOLO6');
    expect(lastQuery().name).toBeUndefined();
    expect(page.products.length).toBe(1);
  });

  it('starts at the first page when a filter changes', async () => {
    const { harness, page } = await open('?page=3');
    page.show({ category: '4' });
    await harness.fixture.whenStable();
    expect(TestBed.inject(Router).url).toBe(`${URL}?category=4`);
  });

  it('moves the switch after the save, and leaves it when the save fails', async () => {
    const { page, render } = await open();
    const answer = new Subject<any>();
    const box = () => render().querySelector<HTMLInputElement>('input[role=switch]');
    products.changeInList.and.returnValue(answer);
    box().click();
    expect(products.changeInList).toHaveBeenCalledOnceWith(5, { available: false }, undefined);
    expect([box().checked, box().disabled]).toEqual([true, true]);
    answer.next({ available: false, quantity: 2 });
    expect([box().checked, box().disabled, page.products[0].quantity]).toEqual([false, false, 2]);

    products.changeInList.and.returnValue(throwError(() => ({ status: 500 })));
    box().click();
    expect([box().checked, box().disabled]).toEqual([false, false]);
  });

  it('saves price and stock from the list, but no price below a running discount', async () => {
    const { page } = await open();
    const product: any = { ...DOLO(), discounted: true, originalPrice: '₹32.00' };
    products.changeInList.and.returnValue(of({ available: true, quantity: 9 }));
    page.setQuantity(product, 9);
    expect(products.changeInList).toHaveBeenCalledOnceWith(5, { quantity: 9 }, undefined);
    expect(product.quantity).toBe(9);

    page.setPrice(product, 30);
    expect(products.changeInList).toHaveBeenCalledTimes(1);
    page.setPrice(product, 35);
    expect(products.changeInList.calls.mostRecent().args[1]).toEqual({ price: 35 });
    expect(products.getListOfProducts).toHaveBeenCalledTimes(2);

    page.setPrice({ ...DOLO() } as any, 0);
    expect(products.changeInList.calls.mostRecent().args[1]).toEqual({ price: 0 });
    expect(products.getListOfProducts).toHaveBeenCalledTimes(3);
  });

  it('deletes after a question that names the product', async () => {
    const { page } = await open();
    products.deleteProduct.and.returnValue(of(null));
    ask.and.returnValue(of(false));
    page.remove(DOLO());
    expect(products.deleteProduct).not.toHaveBeenCalled();
    ask.and.returnValue(of(true));
    page.remove(DOLO());
    expect(ask.calls.mostRecent().args[0].params).toEqual({ name: 'Dolo 650' });
    expect(products.deleteProduct).toHaveBeenCalledOnceWith(5, undefined);
    expect(products.getListOfProducts).toHaveBeenCalledTimes(2);
  });

  it('reads the list again when the drawer closes after it saved something', async () => {
    const { page } = await open();
    page.edit(DOLO());
    expect(page.editing).toEqual({ id: 5 });
    page.editor = { stored: false } as ProductEditorComponent;
    page.closeEditor();
    expect(products.getListOfProducts).toHaveBeenCalledTimes(1);
    page.edit();
    expect(page.editing).toEqual({ id: null });
    page.editor = { stored: true } as ProductEditorComponent;
    page.closeEditor();
    expect(products.getListOfProducts).toHaveBeenCalledTimes(2);
  });

  it('works on the store the platform admin chose, and only for them', async () => {
    const { page } = await open('?store=OTHER', { isSuperadmin: true });
    products.changeInList.and.returnValue(of({ available: false, quantity: 3 }));
    page.setShown(DOLO(), false);
    expect(lastQuery().store).toBe('OTHER');
    expect(products.changeInList.calls.mostRecent().args[2]).toBe('OTHER');
    TestBed.resetTestingModule();

    await open('?store=OTHER', { isAdmin: true });
    expect(lastQuery().store).toBe('TEST_STORE');
  });
});
