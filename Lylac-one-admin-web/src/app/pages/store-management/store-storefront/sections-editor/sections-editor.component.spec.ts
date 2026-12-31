import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, Subject } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../../testing/admin-testing';
import { CrudService } from '../../../shared/services/crud.service';
import { StorefrontFeaturesService } from '../../../shared/services/storefront-features.service';
import { ConfirmService } from '../../../shared/ui/confirm-dialog/confirm.service';
import { newSection } from '../storefront-sections';
import { SectionsEditorComponent } from './sections-editor.component';

describe('SectionsEditorComponent', () => {
  let fixture: ComponentFixture<SectionsEditorComponent>;
  let editor: SectionsEditorComponent;
  let confirm: jasmine.SpyObj<ConfirmService>;
  let edits: number;
  let answer: any;

  beforeEach(() => {
    answer = of(null);
    confirm = jasmine.createSpyObj('ConfirmService', ['ask']);
    TestBed.configureTestingModule(adminTestingModule(SectionsEditorComponent, {
      providers: [
        { provide: ConfirmService, useValue: confirm },
        { provide: CrudService, useValue: { get: () => answer } },
        { provide: StorefrontFeaturesService, useValue: { features: () => of({ offers: true }) } },
      ],
    }));
    fixture = TestBed.createComponent(SectionsEditorComponent);
    editor = fixture.componentInstance;
    edits = 0;
    editor.edited.subscribe(() => edits++);
    fixture.componentRef.setInput('sections', [newSection('HERO'), newSection('CATALOGUE')]);
    fixture.detectChanges();
  });

  afterEach(() => signOutTestAdmin());

  const types = () => editor.sections.map(section => section.sectionType);

  it('offers a switched section only while its feature is on', () => {
    expect(editor.library).toContain('OFFERS');
    expect(editor.library).not.toContain('REVIEWS');
  });

  it('changes the list it was given and says so', () => {
    const list = editor.sections;
    editor.newType = 'FAQ';
    editor.addSection();
    editor.moveSection(2, -1);
    editor.removeSection(0);
    expect(types()).toEqual(['FAQ', 'CATALOGUE']);
    expect(editor.sections).toBe(list);
    expect(edits).toBe(3);
  });

  it('links the notice about unclassified products only for those who may open them', () => {
    answer = of({ unclassified: 3 });
    const notice = (role: string) => {
      signInTestAdmin({ [role]: true });
      const page = TestBed.createComponent(SectionsEditorComponent);
      page.componentRef.setInput('arranged', true);
      page.detectChanges();
      return (page.nativeElement as HTMLElement).querySelector('.ly-notice');
    };
    for (const role of ['isSuperadmin', 'isAdmin', 'isAdminRetail', 'isAdminCatalogue']) {
      expect(notice(role).querySelector('a')).withContext(role).not.toBeNull();
    }
    expect(notice('isAdminStore').textContent).toContain('STOREFRONT.UNCLASSIFIED');
    expect(notice('isAdminStore').querySelector('a')).toBeNull();
  });

  it('stops reading its lists when it closes', () => {
    const lists = answer = new Subject<any>();
    editor.ngOnInit();
    expect(lists.observed).toBeTrue();
    fixture.destroy();
    expect(lists.observed).toBeFalse();
  });

  it('goes back to the default page only after a yes', () => {
    confirm.ask.and.returnValue(of(false));
    editor.resetToDefault();
    expect(types()).toEqual(['HERO', 'CATALOGUE']);
    confirm.ask.and.returnValue(of(true));
    editor.resetToDefault();
    expect(types()).toContain('STORE_INFO');
    expect(edits).toBe(1);
  });
});
