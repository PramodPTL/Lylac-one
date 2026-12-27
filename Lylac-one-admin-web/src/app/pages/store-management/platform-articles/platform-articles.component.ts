import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { Observable, of } from 'rxjs';
import { CrudService } from '../../shared/services/crud.service';
import { StorefrontFeaturesService } from '../../shared/services/storefront-features.service';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { DataColumn, RowAction } from '../../shared/ui/data-table/data-table.component';
import { Tone } from '../../shared/ui/status-badge/status-badge.component';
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
  /** The page shown (from 1), its size and the number of articles on all pages (ADR 0050). */
  page = 1;
  perPage = 20;
  total = 0;
  /** The API returns at most 50 articles a page. */
  readonly pageSizes = [10, 20, 50];
  reviewers: Reviewer[] = [];
  reviewersLoading = false;
  reviewersFailed = false;
  editing: ArticleDraft | null = null;
  editingId: number | null = null;
  editingPublished = false;
  approving: StaffArticle | null = null;
  approveReviewerId: number | null = null;
  rejecting: StaffArticle | null = null;
  rejectNote = '';
  reviewerForm: Reviewer | null = null;
  blockTypes = BLOCK_TYPES;
  /** Translation key of what is wrong with the open form. */
  problem: string | null = null;
  readonly columns: DataColumn[] = [
    { key: 'title', title: 'ARTICLES.ARTICLE' },
    { key: 'status', title: 'ARTICLES.STATUS' },
    { key: 'reviewer', title: 'ARTICLES.REVIEWED' },
  ];
  readonly actions: RowAction[] = [
    { id: 'edit', label: 'ARTICLES.EDIT', when: a => !this.withReviewer(a) },
    { id: 'submit', label: 'ARTICLES.SUBMIT', when: a => a.status === 'DRAFT' || a.draftStatus === 'DRAFT' },
    { id: 'approve', label: 'ARTICLES.APPROVE', when: a => this.withReviewer(a) },
    { id: 'reject', label: 'ARTICLES.SEND_BACK', when: a => this.withReviewer(a) },
    { id: 'archive', label: 'ARTICLES.ARCHIVE', when: a => a.status === 'PUBLISHED' },
    { id: 'reopen', label: 'ARTICLES.REOPEN', when: a => a.status === 'ARCHIVED' },
  ];
  readonly reviewerColumns: DataColumn[] = [
    { key: 'name', title: 'ARTICLES.R_NAME' },
    { key: 'qualification', title: 'ARTICLES.R_QUALIFICATION' },
    { key: 'registration', title: 'ARTICLES.R_REGISTRATION' },
    { key: 'state', title: 'ARTICLES.STATUS' },
  ];
  /** The open form as it was opened, to see whether anything was typed. */
  private opened = '';

  constructor(
    private crud: CrudService,
    private features: StorefrontFeaturesService,
    private toastr: ToastrService,
    private translate: TranslateService,
    private confirm: ConfirmService,
  ) {}

  get checkedReviewers(): Reviewer[] {
    return this.reviewers.filter(r => r.verified && r.active);
  }

  get dirty(): boolean {
    return this.opened !== '' && this.opened !== this.snapshot();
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

  load(page = this.page) {
    this.page = Math.max(1, page);
    this.loading = true;
    this.loadFailed = false;
    const params: any = { page: this.page - 1, count: this.perPage };
    if (this.status) {
      params.status = this.status;
    }
    this.crud.get('/v1/private/platform/articles', params).subscribe(res => {
      const total = Number(res?.recordsTotal) || 0;
      const last = Math.max(1, Math.ceil(total / this.perPage));
      // a change of status or an archive elsewhere can leave fewer pages than the one shown
      if (!(res?.articles || []).length && this.page > last) {
        this.load(last);
        return;
      }
      this.articles = res?.articles || [];
      this.total = total;
      this.loading = false;
    }, () => {
      this.loadFailed = true;
      this.loading = false;
    });
  }

  loadReviewers() {
    this.reviewersLoading = true;
    this.reviewersFailed = false;
    this.crud.get('/v1/private/platform/reviewers').subscribe(res => {
      this.reviewers = res || [];
      this.reviewersLoading = false;
    }, () => {
      this.reviewersFailed = true;
      this.reviewersLoading = false;
    });
  }

  canDeactivate(): Observable<boolean> {
    return !this.dirty ? of(true) : this.confirm.ask({
      heading: 'UI.DISCARD', text: 'UI.DISCARD_TEXT', danger: true,
      confirm: 'UI.DISCARD_CONFIRM', cancel: 'UI.KEEP_EDITING',
    });
  }

  leaveEditor() {
    this.canDeactivate().subscribe(yes => {
      if (yes) {
        this.closeAll();
      }
    });
  }

  act(action: string, article: StaffArticle) {
    switch (action) {
      case 'edit': return this.startEdit(article);
      case 'submit': return this.submit(article);
      case 'approve': return this.startApprove(article);
      case 'reject': return this.startReject(article);
      case 'archive': return this.archive(article);
      case 'reopen': return this.reopen(article);
    }
  }

  withReviewer(article: StaffArticle): boolean {
    return article.status === 'IN_REVIEW' || article.draftStatus === 'IN_REVIEW';
  }

  tone(article: StaffArticle): Tone {
    return article.status === 'PUBLISHED' ? 'success' : (article.status === 'IN_REVIEW' ? 'pending' : 'neutral');
  }

  setPerPage(size: number) {
    this.perPage = size;
    this.load(1);
  }

  startCreate() {
    this.closeAll();
    this.editingId = null;
    this.editingPublished = false;
    this.editing = { slug: '', title: '', summary: '', category: '', author: '', blocks: [emptyBlock('PARAGRAPH')] };
    this.opened = this.snapshot();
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
    this.opened = this.snapshot();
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
    this.problem = articleProblem(this.editing);
    if (this.problem) {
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
    this.opened = this.snapshot();
  }

  approve() {
    if (!this.approveReviewerId) {
      this.problem = 'ARTICLES.CHOOSE_REVIEWER';
      return;
    }
    this.run(this.crud.post(`/v1/private/platform/articles/${this.approving.id}/approve`,
      { reviewerId: Number(this.approveReviewerId) }), 'ARTICLES.APPROVED');
  }

  startReject(article: StaffArticle) {
    this.closeAll();
    this.rejecting = article;
    this.rejectNote = '';
    this.opened = this.snapshot();
  }

  reject() {
    if (!this.rejectNote.trim()) {
      this.problem = 'ARTICLES.NOTE_REQUIRED';
      return;
    }
    const url = `/v1/private/platform/articles/${this.rejecting.id}/reject`;
    this.run(this.crud.post(url, { note: this.rejectNote.trim() }), 'ARTICLES.SENT_BACK');
  }

  archive(article: StaffArticle) {
    this.confirm.ask({
      heading: 'ARTICLES.ARCHIVE_HEADING', text: 'ARTICLES.ARCHIVE_CONFIRM', confirm: 'ARTICLES.ARCHIVE',
      params: { title: article.title }, danger: true,
    }).subscribe(yes => {
      if (yes) {
        this.run(this.crud.post(`/v1/private/platform/articles/${article.id}/archive`, {}), 'ARTICLES.ARCHIVED');
      }
    });
  }

  reopen(article: StaffArticle) {
    this.run(this.crud.post(`/v1/private/platform/articles/${article.id}/reopen`, {}), 'ARTICLES.REOPENED');
  }

  startReviewer(reviewer?: Reviewer) {
    this.closeAll();
    this.reviewerForm = reviewer ? { ...reviewer }
      : { name: '', qualification: '', registrationNo: '', council: '', verified: false, active: true };
    this.opened = this.snapshot();
  }

  saveReviewer() {
    const r = this.reviewerForm;
    if (!r.name.trim() || !r.qualification.trim() || !r.registrationNo.trim() || !r.council.trim()) {
      this.problem = 'ARTICLES.FIELDS_REQUIRED';
      return;
    }
    const call = r.id
      ? this.crud.put(`/v1/private/platform/reviewers/${r.id}`, r)
      : this.crud.post('/v1/private/platform/reviewers', r);
    this.saving = true;
    call.subscribe(() => {
      this.saving = false;
      this.toastr.success(this.translate.instant('ARTICLES.REVIEWER_SAVED'));
      this.closeAll();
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
    this.problem = null;
    this.opened = '';
  }

  private snapshot(): string {
    return JSON.stringify([this.editing, this.reviewerForm, this.approveReviewerId, this.rejectNote]);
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
