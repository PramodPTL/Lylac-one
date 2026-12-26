import { NO_ERRORS_SCHEMA } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { QuillModule } from 'ngx-quill';
import { of, throwError } from 'rxjs';

import { AdminTestingModule } from '../../../../testing/admin-testing.module';
import { ConfigService } from '../../../shared/services/config.service';
import { CategoryService } from '../services/category.service';
import { CategoryFormComponent } from './category-form.component';

describe('CategoryFormComponent', () => {
  let form: CategoryFormComponent;
  let fixture: ComponentFixture<CategoryFormComponent>;
  let categories: jasmine.SpyObj<CategoryService>;
  let saved: jasmine.Spy;

  const list = [
    {
      id: 1, code: 'fever', sortOrder: 1,
      children: [{ id: 2, code: 'syrup', sortOrder: 4, children: [{ id: 3, code: 'kids' }] }],
    },
    { id: 9, code: 'baby', sortOrder: 6 },
  ];
  const syrup = {
    id: 2, code: 'syrup', sortOrder: 4, visible: true, featured: true, parent: { id: 1, code: 'fever' },
    descriptions: [{ language: 'en', name: 'Syrup', friendlyUrl: 'syrup', highlights: 'Sweet' }],
  };

  const create = (id: number | null) => {
    fixture = TestBed.createComponent(CategoryFormComponent);
    form = fixture.componentInstance;
    form.categoryId = id;
    form.saved.subscribe(saved = jasmine.createSpy('saved'));
    fixture.detectChanges();
  };

  beforeEach(() => {
    categories = jasmine.createSpyObj('CategoryService',
      ['getCategoryById', 'getListOfCategories', 'addCategory', 'changeCategory']);
    categories.getCategoryById.and.returnValue(of(syrup));
    categories.getListOfCategories.and.returnValue(of({ categories: list }));
    categories.addCategory.and.returnValue(of({}));
    categories.changeCategory.and.returnValue(of({}));
    TestBed.configureTestingModule({
      imports: [AdminTestingModule, QuillModule],
      declarations: [CategoryFormComponent],
      providers: [
        { provide: CategoryService, useValue: categories },
        { provide: ConfigService, useValue: { getListOfSupportedLanguages: () => of([{ code: 'en' }]) } },
      ],
      schemas: [NO_ERRORS_SCHEMA],
    });
  });

  it('adds a category from its name alone, at the end of its level', () => {
    create(null);
    form.descriptions.at(0).patchValue({ name: 'Fever and pain' });
    form.changeName(0);
    form.form.patchValue({ parent: '1' });
    form.save();
    expect(categories.addCategory).toHaveBeenCalledWith(jasmine.objectContaining({
      code: 'fever-and-pain', visible: true, sortOrder: 5, parent: { id: 1, code: 'fever' },
      descriptions: [jasmine.objectContaining(
        { language: 'en', name: 'Fever and pain', friendlyUrl: 'fever-and-pain' })],
    }), undefined);
    expect(saved).toHaveBeenCalled();
  });

  it('does not offer the category itself or one below it as parent', () => {
    create(2);
    expect(form.parents.map(p => p.value)).toEqual(['1', '9']);
  });

  it('keeps place, code and featured when only a text changes', () => {
    create(2);
    form.descriptions.at(0).patchValue({ name: 'Syrups' });
    form.save();
    expect(categories.changeCategory).toHaveBeenCalledTimes(1);
    const [id, change] = categories.changeCategory.calls.mostRecent().args as any[];
    expect(id).toBe(2);
    expect(change).toEqual(jasmine.objectContaining({ sortOrder: 4, parent: { id: 1, code: 'fever' } }));
    expect('code' in change || 'featured' in change).toBeFalse();
    expect(change.descriptions[0]).toEqual(jasmine.objectContaining({ name: 'Syrups', highlights: 'Sweet' }));
  });

  it('saves the categories below a moved one again, so that they get their new place', () => {
    create(2);
    form.form.patchValue({ parent: '' });
    form.save();
    expect(categories.changeCategory.calls.allArgs().map(([id, change]) => [id, change.parent, change.sortOrder]))
      .toEqual([[2, null, 7], [3, undefined, undefined]]);
  });

  it('says that the code is taken and stays open', () => {
    categories.addCategory.and.returnValue(throwError(() => ({ status: 409 })));
    create(null);
    form.descriptions.at(0).patchValue({ name: 'Baby' });
    form.changeName(0);
    form.save();
    expect(form.form.controls.code.errors).toEqual({ taken: true });
    expect(form.more).toBeTrue();
    expect(saved).not.toHaveBeenCalled();
  });
});
