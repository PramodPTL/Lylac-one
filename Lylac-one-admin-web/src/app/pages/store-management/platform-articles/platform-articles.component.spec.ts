import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { ToastrService } from 'ngx-toastr';
import { of } from 'rxjs';

import { adminTestingModule } from '../../../../testing/admin-testing';
import { CrudService } from '../../shared/services/crud.service';
import { StorefrontFeaturesService } from '../../shared/services/storefront-features.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { PlatformArticlesComponent } from './platform-articles.component';

describe('PlatformArticlesComponent', () => {
  let crud: jasmine.SpyObj<CrudService>;
  let confirm: jasmine.SpyObj<ConfirmService>;
  let fixture: ComponentFixture<PlatformArticlesComponent>;

  const article: any = {
    id: 5, slug: 'sleep', title: 'Sleep', summary: 'Sleep well', category: 'Wellness', author: 'Lylac-One',
    status: 'PUBLISHED', blocks: [{ type: 'PARAGRAPH', text: 'Rest.' }],
  };
  const open = (on = true, articles = [article]) => {
    crud.get.and.callFake((url: string) => of(url.endsWith('reviewers') ? [] : { articles }));
    TestBed.configureTestingModule(adminTestingModule(PlatformArticlesComponent, {
      imports: [RouterModule, SharedUiModule, NbEvaIconsModule],
      providers: [
        { provide: CrudService, useValue: crud },
        { provide: ConfirmService, useValue: confirm },
        { provide: StorefrontFeaturesService, useValue: { isOn: () => of(on) } },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
      ],
    }));
    fixture = TestBed.createComponent(PlatformArticlesComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  };
  const buttons = (): string[] => Array.from<HTMLElement>(fixture.nativeElement.querySelectorAll('tbody button'))
    .map(b => b.textContent.trim());

  beforeEach(() => {
    crud = jasmine.createSpyObj('CrudService', { get: of({}), put: of({}), post: of({}) });
    confirm = jasmine.createSpyObj('ConfirmService', { ask: of(false) });
  });

  it('asks the API for nothing while articles are off', () => {
    open(false);
    expect(crud.get).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('button')).toBeNull();
  });

  it('offers only the steps an article can take', () => {
    open(true, [article]);
    expect(buttons()).toEqual(['ARTICLES.EDIT', 'ARTICLES.ARCHIVE']);
  });

  it('offers a decision, not a change, while the reviewer has it', () => {
    open(true, [{ ...article, status: 'IN_REVIEW' }]);
    expect(buttons()).toEqual(['ARTICLES.APPROVE', 'ARTICLES.SEND_BACK']);
  });

  it('archives only after a yes', () => {
    const page = open();
    page.archive(article);
    expect(crud.post).not.toHaveBeenCalled();
    confirm.ask.and.returnValue(of(true));
    page.archive(article);
    expect(crud.post).toHaveBeenCalledWith('/v1/private/platform/articles/5/archive', {});
  });

  it('asks before typed words are lost, and not otherwise', () => {
    const page = open();
    page.startEdit(article);
    page.canDeactivate().subscribe(yes => expect(yes).toBeTrue());
    expect(confirm.ask).not.toHaveBeenCalled();

    page.editing.blocks[0].text = 'Rest well.';
    page.leaveEditor();
    expect(confirm.ask).toHaveBeenCalled();
    expect(page.editing).not.toBeNull();
  });

  it('says what is wrong and sends nothing', () => {
    const page = open();
    page.startCreate();
    page.save();
    expect(page.problem).toBe('ARTICLES.SLUG_INVALID');
    page.startApprove(article);
    page.approve();
    expect(page.problem).toBe('ARTICLES.CHOOSE_REVIEWER');
    expect(crud.post).not.toHaveBeenCalled();
    // a drawer cannot open without the page layout, so close it before the next check of the view
    page.closeAll();
  });
});
