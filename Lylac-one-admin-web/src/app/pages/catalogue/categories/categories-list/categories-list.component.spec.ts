import { NO_ERRORS_SCHEMA } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, Router } from '@angular/router';
import { of, throwError } from 'rxjs';

import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { ConfirmService } from '../../../shared/ui/confirm-dialog/confirm.service';
import { ProductService } from '../../products/services/product.service';
import { CategoryService } from '../services/category.service';
import { CategoriesListComponent } from './categories-list.component';
import { categoryNodes, flat } from './category-node';

const tree = () => [
  { id: 2, code: 'vitamins', sortOrder: 2, visible: true, children: [] },
  {
    id: 1, code: 'fever', sortOrder: 1, visible: true, description: { name: 'Fever' },
    children: [{ id: 5, code: 'syrup', sortOrder: 9 }, { id: 4, code: 'tablet', sortOrder: 1 }],
  },
  { id: 3, code: 'baby', sortOrder: 3, visible: false, children: [] },
];

describe('CategoriesListComponent', () => {
  let fixture: ComponentFixture<CategoriesListComponent>;
  let page: CategoriesListComponent;
  let categories: jasmine.SpyObj<CategoryService>;
  let products: Record<number, number>;
  let ask: jasmine.Spy;
  let snapshot: any;

  const create = () => {
    fixture = TestBed.createComponent(CategoriesListComponent);
    page = fixture.componentInstance;
    fixture.detectChanges();
  };

  beforeEach(() => {
    localStorage.setItem('merchant', 'citycare');
    localStorage.setItem('roles', '{}');
    products = {};
    snapshot = { paramMap: convertToParamMap({}), data: {} };
    ask = jasmine.createSpy('ask').and.returnValue(of(true));
    categories = jasmine.createSpyObj('CategoryService',
      ['getListOfCategories', 'changeCategory', 'updateCategoryVisibility', 'deleteCategory']);
    categories.getListOfCategories.and.callFake(() => of({ categories: tree(), recordsTotal: 5 }));
    categories.changeCategory.and.returnValue(of({}));
    categories.deleteCategory.and.returnValue(of(null));
    TestBed.configureTestingModule({
      imports: [AdminTestingModule],
      declarations: [CategoriesListComponent],
      providers: [
        { provide: CategoryService, useValue: categories },
        {
          provide: ProductService,
          useValue: { getListOfProducts: ({ categoryIds }) => of({ recordsTotal: products[categoryIds] ?? 0 }) },
        },
        { provide: ConfirmService, useValue: { ask } },
        { provide: ActivatedRoute, useValue: { snapshot, queryParamMap: of(convertToParamMap({})) } },
      ],
      schemas: [NO_ERRORS_SCHEMA],
    });
  });

  afterEach(() => ['merchant', 'roles'].forEach(key => localStorage.removeItem(key)));

  it('shows every level in its order', () => {
    expect(flat(categoryNodes(tree())).map(r => [r.node.name, r.depth])).toEqual(
      [['Fever', 0], ['tablet', 1], ['syrup', 1], ['vitamins', 0], ['baby', 0]]);
  });

  it('stores only the positions that changed', () => {
    create();
    page.place(page.nodes, 2, 1);
    expect(page.nodes.map(n => n.id)).toEqual([1, 3, 2]);
    expect(categories.changeCategory.calls.allArgs()).toEqual(
      [[3, { sortOrder: 2 }, undefined], [2, { sortOrder: 3 }, undefined]]);
    expect(page.ordering).toBeFalse();
  });

  it('shows the stored order again when a position is not saved', () => {
    create();
    categories.changeCategory.and.returnValue(throwError(() => new Error()));
    page.place(page.nodes, 0, 1);
    expect(page.nodes.map(n => n.id)).toEqual([1, 2, 3]);
    expect(categories.getListOfCategories).toHaveBeenCalledTimes(2);
  });

  it('moves the switch only when the change is stored', () => {
    create();
    categories.updateCategoryVisibility.and.returnValue(throwError(() => new Error()));
    page.setVisible(page.nodes[0], false);
    expect(page.nodes[0].visible).toBeTrue();
    categories.updateCategoryVisibility.and.returnValue(of(null));
    page.setVisible(page.nodes[0], false);
    expect(page.nodes[0].visible).toBeFalse();
  });

  it('deletes an empty category after a question that names it', () => {
    create();
    page.remove(page.nodes[1]);
    expect(ask.calls.mostRecent().args[0]).toEqual(jasmine.objectContaining(
      { heading: 'CATEGORIES.DELETE', danger: true, params: { name: 'vitamins', count: 0 } }));
    expect(categories.deleteCategory).toHaveBeenCalledWith(2, undefined);
  });

  it('never deletes while a subcategory has products, and leads to them', () => {
    products[5] = 3;
    create();
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    page.remove(page.nodes[0]);
    expect(ask.calls.mostRecent().args[0].heading).toBe('CATEGORIES.NOT_EMPTY');
    expect(categories.deleteCategory).not.toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith(['/pages/catalogue/products/products-list'],
      { queryParams: { category: 5, store: undefined } });
  });

  it('does not delete when the products cannot be counted', () => {
    create();
    spyOn(TestBed.inject(ProductService), 'getListOfProducts').and.returnValues(
      of({}), throwError(() => new Error()));
    spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    page.remove(page.nodes[1]);
    page.remove(page.nodes[1]);
    expect(categories.deleteCategory).not.toHaveBeenCalled();
  });

  it('opens the drawer for the addresses of the former pages', () => {
    snapshot.paramMap = convertToParamMap({ id: '4' });
    create();
    expect(page.editing).toEqual({ id: 4 });
  });
});
