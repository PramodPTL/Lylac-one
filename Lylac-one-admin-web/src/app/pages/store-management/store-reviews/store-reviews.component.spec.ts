import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule } from '../../../../testing/admin-testing';
import { CrudService } from '../../shared/services/crud.service';
import { StorefrontFeaturesService } from '../../shared/services/storefront-features.service';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { StaffReview } from './review-list';
import { StoreReviewsComponent } from './store-reviews.component';

describe('StoreReviewsComponent', () => {
  let crud: jasmine.SpyObj<CrudService>;
  let fixture: ComponentFixture<StoreReviewsComponent>;

  const review: StaffReview = {
    id: 3, kind: 'store', rating: 4, text: 'Quick', firstName: 'Asha', orderId: 12, status: 'REPORTED',
  };
  const open = (platform = false, on = true) => {
    TestBed.configureTestingModule(adminTestingModule(StoreReviewsComponent, {
      imports: [RouterModule, SharedUiModule, NbEvaIconsModule],
      providers: [
        { provide: CrudService, useValue: crud },
        { provide: StorefrontFeaturesService, useValue: { isOn: () => of(on) } },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
      ],
    }));
    fixture = TestBed.createComponent(StoreReviewsComponent);
    fixture.componentInstance.platform = platform;
    fixture.detectChanges();
    return fixture.componentInstance;
  };
  const buttons = (): string[] => Array.from<HTMLElement>(fixture.nativeElement.querySelectorAll('li button'))
    .map(b => b.textContent.trim());

  beforeEach(() => {
    crud = jasmine.createSpyObj('CrudService', {
      get: of({ reviews: [review], totalPages: 1 }), put: of({}), post: of({}),
    });
  });

  it('asks the API for nothing while reviews are off', () => {
    open(false, false);
    expect(crud.get).not.toHaveBeenCalled();
  });

  it('lets a pharmacy reply and report, not hide', () => {
    open();
    expect(crud.get).toHaveBeenCalledWith('/v1/private/reviews', { kind: 'store', page: 0, count: 20 });
    expect(buttons()).toEqual(['REVIEWS.REPLY', 'REVIEWS.REPORT']);
  });

  it('starts Lylac-One at the reported reviews, to publish or hide', () => {
    open(true);
    expect(crud.get).toHaveBeenCalledWith('/v1/private/platform/reviews',
      { kind: 'store', page: 0, count: 20, status: 'REPORTED' });
    expect(buttons()).toEqual(['REVIEWS.PUBLISH', 'REVIEWS.HIDE']);
  });

  it('sends a decision with its reason, and asks for a missing one', () => {
    const page = open(true);
    page.startDecision(review, 'HIDDEN');
    page.sendDecision();
    expect(page.problem).toBe('REVIEWS.REASON_EMPTY');
    expect(crud.put).not.toHaveBeenCalled();

    page.reasonText = ' Insult ';
    page.sendDecision();
    expect(crud.put).toHaveBeenCalledWith('/v1/private/platform/reviews/store/3/status',
      { status: 'HIDDEN', reason: 'Insult' });
    expect(page.deciding).toBeNull();
  });

  it('keeps a typed reply when saving fails', () => {
    const page = open();
    crud.put.and.returnValue(throwError(() => ({ error: {} })));
    page.startReply(review);
    page.replyText = 'Thank you';
    page.sendReply();
    expect(page.replying).toBe(review);
    expect(page.replyText).toBe('Thank you');
  });

  it('loads the product reviews when their tab is chosen', () => {
    const page = open();
    page.show('product');
    expect(crud.get.calls.mostRecent().args[1]).toEqual({ kind: 'product', page: 0, count: 20 });
  });
});
