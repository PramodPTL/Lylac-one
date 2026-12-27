import { Component, Input, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { CrudService } from '../../shared/services/crud.service';
import { StorefrontFeaturesService } from '../../shared/services/storefront-features.service';
import { Tone } from '../../shared/ui/status-badge/status-badge.component';
import {
  MAX_REASON, MAX_REPLY, ReviewKind, ReviewStatus, StaffReview, reasonProblem, replyProblem, reviewSource,
  starsLabel, statusKey,
} from './review-list';

/**
 * Reviews of the pharmacy and its products (storefront plan R4, §13), or, with platform set,
 * Lylac-One's moderation queue. Staff reply once and may change the reply, and report a review to
 * Lylac-One; they cannot hide or delete one. Lylac-One publishes or hides with a reason. Shown only
 * while the reviews switch is on (ADR 0044).
 */
@Component({
  selector: 'ngx-store-reviews',
  templateUrl: './store-reviews.component.html',
  styleUrls: ['./store-reviews.component.scss'],
  standalone: false,
})
export class StoreReviewsComponent implements OnInit {
  @Input() platform = false;

  enabled = false;
  loading = true;
  loadFailed = false;
  saving = false;
  kind: ReviewKind = 'store';
  status: ReviewStatus | '' = '';
  reviews: StaffReview[] = [];
  page = 0;
  totalPages = 0;
  replying: StaffReview | null = null;
  replyText = '';
  reporting: StaffReview | null = null;
  reasonText = '';
  deciding: { review: StaffReview; status: ReviewStatus } | null = null;
  maxReply = MAX_REPLY;
  maxReason = MAX_REASON;
  starsLabel = starsLabel;
  statusKey = statusKey;
  reviewSource = reviewSource;
  /** Translation key of what is wrong with the open form. */
  problem: string | null = null;
  readonly kinds: { value: ReviewKind; label: string }[] = [
    { value: 'store', label: 'REVIEWS.KIND_STORE' },
    { value: 'product', label: 'REVIEWS.KIND_PRODUCT' },
  ];

  constructor(
    private crud: CrudService,
    private features: StorefrontFeaturesService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) {}

  private get base(): string {
    return this.platform ? '/v1/private/platform/reviews' : '/v1/private/reviews';
  }

  ngOnInit() {
    if (this.platform) {
      this.status = 'REPORTED';
    }
    this.features.isOn('reviews').subscribe(on => {
      this.enabled = on;
      if (on) {
        this.load();
      } else {
        this.loading = false;
      }
    });
  }

  load(page = 0) {
    this.loading = true;
    this.loadFailed = false;
    const params: any = { kind: this.kind, page, count: 20 };
    if (this.status) {
      params.status = this.status;
    }
    this.crud.get(this.base, params).subscribe(res => {
      const pages = res?.totalPages || 0;
      // a review moved out of this status elsewhere can leave fewer pages than the one asked for
      if (!(res?.reviews || []).length && page > 0 && page >= pages) {
        this.load(Math.max(0, pages - 1));
        return;
      }
      this.reviews = res?.reviews || [];
      this.page = page;
      this.totalPages = res?.totalPages || 0;
      this.loading = false;
    }, () => {
      this.loadFailed = true;
      this.loading = false;
    });
  }

  tone(status: ReviewStatus): Tone {
    return status === 'PUBLISHED' ? 'success' : (status === 'REPORTED' ? 'pending' : 'danger');
  }

  show(kind: ReviewKind) {
    if (kind !== this.kind) {
      this.kind = kind;
      this.cancel();
      this.reviews = [];
      this.load();
    }
  }

  startReply(review: StaffReview) {
    this.cancel();
    this.replying = review;
    this.replyText = review.reply || '';
  }

  startReport(review: StaffReview) {
    this.cancel();
    this.reporting = review;
    this.reasonText = '';
  }

  startDecision(review: StaffReview, status: ReviewStatus) {
    this.cancel();
    this.deciding = { review, status };
    this.reasonText = '';
  }

  cancel() {
    this.replying = null;
    this.reporting = null;
    this.deciding = null;
    this.problem = null;
  }

  sendReply() {
    this.problem = replyProblem(this.replyText);
    if (this.problem) {
      return;
    }
    const review = this.replying;
    this.run(this.crud.put(`/v1/private/reviews/${review.kind}/${review.id}/reply`, { reply: this.replyText.trim() }),
      'REVIEWS.REPLY_SAVED');
  }

  sendReport() {
    this.problem = reasonProblem(this.reasonText);
    if (this.problem) {
      return;
    }
    const review = this.reporting;
    const path = `/v1/private/reviews/${review.kind}/${review.id}/report`;
    this.run(this.crud.post(path, { reason: this.reasonText.trim() }), 'REVIEWS.REPORT_SENT');
  }

  sendDecision() {
    this.problem = reasonProblem(this.reasonText);
    if (this.problem) {
      return;
    }
    const { review, status } = this.deciding;
    this.run(this.crud.put(`/v1/private/platform/reviews/${review.kind}/${review.id}/status`,
      { status, reason: this.reasonText.trim() }), 'REVIEWS.DECISION_SAVED');
  }

  private run(call: any, done: string) {
    this.saving = true;
    call.subscribe(() => {
      this.saving = false;
      this.toastr.success(this.translate.instant(done));
      this.cancel();
      this.load(this.page);
    }, error => {
      this.saving = false;
      this.toastr.error(error?.error?.message || this.translate.instant('REVIEWS.SAVE_FAILED'));
    });
  }
}
