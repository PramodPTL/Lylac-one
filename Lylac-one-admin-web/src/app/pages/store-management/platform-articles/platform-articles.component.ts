import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { CrudService } from '../../shared/services/crud.service';
import { StorefrontFeaturesService } from '../../shared/services/storefront-features.service';
import {
  ArticleBlock, ArticleDraft, BLOCK_TYPES, BlockType, articleProblem, emptyBlock, moveBlock, slugFrom, toArticleBody,
} from './article-form';

interface StaffArticle extends ArticleDraft {
  id: number;
  status: 'DRAFT' | 'IN_REVIEW' | 'PUBLISHED' | 'ARCHIVED';
  reviewerName?: string | null;
  reviewedAt?: string | null;
  publishedAt?: string | null;
  updatedAt?: string | null;
  dueForReview?: boolean;
  hidden?: boolean;
  draftStatus?: 'DRAFT' | 'IN_REVIEW' | null;
  draftTitle?: string | null;
  draftSummary?: string | null;
  draftBlocks?: ArticleBlock[] | null;
  reviewNote?: string | null;
  mine?: boolean;
}

interface Reviewer {
  id?: number;
  name: string;
  qualification: string;
  registrationNo: string;
  council: string;
  verified: boolean;
  verifiedAt?: string | null;
  active: boolean;
}

/**
 * Lylac-One's health article library (storefront plan R5, §9.4 and §13): write and change articles
 * as blocks, send them for review, approve with a checked reviewer or send back with a note,
 * archive and reopen; and the list of medical reviewers. Platform admin only; shown only while the
 * articles switch is on (ADR 0044). Nothing is published without a reviewer.
 */
@Component({
  selector: 'ngx-platform-articles',
  templateUrl: './platform-articles.component.html',
  styleUrls: ['./platform-articles.component.scss'],
  standalone: false,
})
export class PlatformArticlesComponent implements OnInit {
  enabled = false;
  loading = true;
  loadFailed = false;
  saving = false;
  status = '';
  articles: StaffArticle[] = [];
  reviewers: Reviewer[] = [];
  editing: ArticleDraft | null = null;
  editingId: number | null = null;
  editingPublished = false;
  approving: StaffArticle | null = null;
  approveReviewerId: number | null = null;
  rejecting: StaffArticle | null = null;
  rejectNote = '';
  reviewerForm: Reviewer | null = null;
  blockTypes = BLOCK_TYPES;

  constructor(
    private crud: CrudService,
    private features: StorefrontFeaturesService,
    private toastr: ToastrService,
    private translate: TranslateService,
  ) {}

  get checkedReviewers(): Reviewer[] {
    return this.reviewers.filter(r => r.verified && r.active);
  }

  ngOnInit() {
    this.features.isOn('articles').subscribe(on => {
      this.enabled = on;
      if (on) {
        this.load();
        this.loadReviewers();
      } else {
        this.loading = false;
      }
    });
  }

  load() {
    this.loading = true;
    this.loadFailed = false;
    const params: any = { page: 0, count: 50 };
    if (this.status) {
      params.status = this.status;
    }
    this.crud.get('/v1/private/platform/articles', params).subscribe(res => {
      this.articles = res?.articles || [];
      this.loading = false;
    }, () => {
      this.loadFailed = true;
      this.loading = false;
    });
  }

  loadReviewers() {
    this.crud.get('/v1/private/platform/reviewers')
      .subscribe(res => this.reviewers = res || [], () => this.reviewers = []);
  }

  startCreate() {
    this.closeAll();
    this.editingId = null;
    this.editingPublished = false;
    this.editing = { slug: '', title: '', summary: '', category: '', author: '', blocks: [emptyBlock('PARAGRAPH')] };
  }

  startEdit(article: StaffArticle) {
    this.closeAll();
    this.editingId = article.id;
    this.editingPublished = article.status === 'PUBLISHED';
    const copy = article.draftStatus === 'DRAFT';
    this.editing = {
      slug: article.slug,
      title: (copy ? article.draftTitle : article.title) || '',
      summary: (copy ? article.draftSummary : article.summary) || '',
      category: article.category,
      cover: article.cover,
      author: article.author,
      metaTitle: article.metaTitle,
      metaDescription: article.metaDescription,
      blocks: JSON.parse(JSON.stringify((copy ? article.draftBlocks : article.blocks) || [])),
    };
  }

  fillSlug() {
    if (this.editing && !this.editingId && !this.editing.slug) {
      this.editing.slug = slugFrom(this.editing.title);
    }
  }

  addBlock(type: BlockType) {
    this.editing.blocks = [...this.editing.blocks, emptyBlock(type)];
  }

  removeBlock(index: number) {
    this.editing.blocks = this.editing.blocks.filter((_, i) => i !== index);
  }

  move(index: number, step: number) {
    this.editing.blocks = moveBlock(this.editing.blocks, index, step);
  }

  listText(block: ArticleBlock): string {
    return (block.items || []).join('\n');
  }

  setListText(block: ArticleBlock, value: string) {
    block.items = value.split('\n');
  }

  save() {
    const problem = articleProblem(this.editing);
    if (problem) {
      this.toastr.error(this.translate.instant(problem));
      return;
    }
    const body = toArticleBody(this.editing);
    const call = this.editingId
      ? this.crud.put(`/v1/private/platform/articles/${this.editingId}`, body)
      : this.crud.post('/v1/private/platform/articles', body);
    this.run(call, 'ARTICLES.SAVED');
  }

  submit(article: StaffArticle) {
    this.run(this.crud.post(`/v1/private/platform/articles/${article.id}/submit`, {}), 'ARTICLES.SUBMITTED');
  }

  startApprove(article: StaffArticle) {
    this.closeAll();
    this.approving = article;
    this.approveReviewerId = null;
  }

  approve() {
    if (!this.approveReviewerId) {
      this.toastr.error(this.translate.instant('ARTICLES.CHOOSE_REVIEWER'));
      return;
    }
    this.run(this.crud.post(`/v1/private/platform/articles/${this.approving.id}/approve`,
      { reviewerId: Number(this.approveReviewerId) }), 'ARTICLES.APPROVED');
  }

  startReject(article: StaffArticle) {
    this.closeAll();
    this.rejecting = article;
    this.rejectNote = '';
  }

  reject() {
    if (!this.rejectNote.trim()) {
      this.toastr.error(this.translate.instant('ARTICLES.NOTE_REQUIRED'));
      return;
    }
    const url = `/v1/private/platform/articles/${this.rejecting.id}/reject`;
    this.run(this.crud.post(url, { note: this.rejectNote.trim() }), 'ARTICLES.SENT_BACK');
  }

  archive(article: StaffArticle) {
    if (window.confirm(this.translate.instant('ARTICLES.ARCHIVE_CONFIRM', { title: article.title }))) {
      this.run(this.crud.post(`/v1/private/platform/articles/${article.id}/archive`, {}), 'ARTICLES.ARCHIVED');
    }
  }

  reopen(article: StaffArticle) {
    this.run(this.crud.post(`/v1/private/platform/articles/${article.id}/reopen`, {}), 'ARTICLES.REOPENED');
  }

  startReviewer(reviewer?: Reviewer) {
    this.closeAll();
    this.reviewerForm = reviewer ? { ...reviewer }
      : { name: '', qualification: '', registrationNo: '', council: '', verified: false, active: true };
  }

  saveReviewer() {
    const r = this.reviewerForm;
    if (!r.name.trim() || !r.qualification.trim() || !r.registrationNo.trim() || !r.council.trim()) {
      this.toastr.error(this.translate.instant('ARTICLES.FIELDS_REQUIRED'));
      return;
    }
    const call = r.id
      ? this.crud.put(`/v1/private/platform/reviewers/${r.id}`, r)
      : this.crud.post('/v1/private/platform/reviewers', r);
    this.saving = true;
    call.subscribe(() => {
      this.saving = false;
      this.toastr.success(this.translate.instant('ARTICLES.REVIEWER_SAVED'));
      this.reviewerForm = null;
      this.loadReviewers();
    }, error => {
      this.saving = false;
      this.toastr.error(error?.error?.message || this.translate.instant('ARTICLES.SAVE_FAILED'));
    });
  }

  closeAll() {
    this.editing = null;
    this.approving = null;
    this.rejecting = null;
    this.reviewerForm = null;
  }

  private run(call: any, done: string) {
    this.saving = true;
    call.subscribe(() => {
      this.saving = false;
      this.toastr.success(this.translate.instant(done));
      this.closeAll();
      this.load();
    }, error => {
      this.saving = false;
      this.toastr.error(error?.error?.message || this.translate.instant('ARTICLES.SAVE_FAILED'));
    });
  }
}
