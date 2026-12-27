import { Component, OnInit } from '@angular/core';
import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';

import { ErpService } from '../services/erp.service';
import { ErpColumn, ErpRowAction } from '../shared/erp-table.component';
import { PagedList } from '../../shared/utils/paged-list';

/** Issued documents: search, original PDF, reprints and attachments (plan V9.4). */
@Component({
  selector: 'ngx-erp-documents',
  templateUrl: './erp-documents.component.html',
  styleUrls: ['../erp-page.scss'],
  standalone: false,
})
export class ErpDocumentsComponent implements OnInit {
  filter = { q: '', type: '', from: '', to: '' };
  types = ['SALES_INVOICE', 'CREDIT_NOTE', 'PURCHASE_BILL'];
  /** The branch's documents, paged and sorted by the API (ADR 0050); the form above sets the filters. */
  readonly list = new PagedList(p => this.erp.getPage('/documents', p), { size: 50 });
  selected: any = null;

  columns: ErpColumn[] = [
    { key: 'docDate', title: 'ERP.COL.DATE', type: 'date', sort: 'date' },
    { key: 'number', title: 'ERP.COL.NUMBER', sort: 'number' },
    { key: 'docType', title: 'ERP.COL.TYPE', type: 'badge' },
    { key: 'partyName', title: 'ERP.COL.PARTY', sort: 'party' },
    { key: 'amount', title: 'ERP.COL.AMOUNT', type: 'money', sort: 'amount' },
    { key: 'pdfStatus', title: 'ERP.DOC.PDF', type: 'badge' },
    { key: 'printCount', title: 'ERP.DOC.REPRINTS', type: 'number' },
  ];
  actions: ErpRowAction[] = [
    { id: 'pdf', label: 'ERP.DOC.OPEN_PDF' },
    { id: 'reprint', label: 'ERP.DOC.REPRINT' },
    { id: 'details', label: 'ERP.DOC.DETAILS' },
  ];
  attachmentColumns: ErpColumn[] = [
    { key: 'fileName', title: 'ERP.COL.FILE' },
    { key: 'contentType', title: 'ERP.COL.TYPE' },
    { key: 'sizeBytes', title: 'ERP.DOC.BYTES', type: 'number' },
    { key: 'uploadedBy', title: 'ERP.COL.USER' },
    { key: 'createdAt', title: 'ERP.COL.WHEN', type: 'datetime' },
  ];
  attachmentActions: ErpRowAction[] = [{ id: 'download', label: 'ERP.DOC.DOWNLOAD' }];

  constructor(private erp: ErpService, private toastr: ToastrService, private translate: TranslateService) { }

  ngOnInit() {
    this.search();
  }

  search() {
    this.list.setFilters({ ...this.filter });
  }

  onAction(e: { action: string; row: any }) {
    if (e.action === 'pdf') {
      this.erp.blob(`/documents/${e.row.id}/pdf`).subscribe(b => this.erp.open(b));
    } else if (e.action === 'reprint') {
      this.erp.postBlob(`/documents/${e.row.id}/reprint`, {}).subscribe(b => {
        this.erp.open(b);
        this.search();
      });
    } else {
      this.erp.get(`/documents/${e.row.id}`).subscribe(d => this.selected = d);
    }
  }

  onAttachmentAction(e: { action: string; row: any }) {
    this.erp.blob(`/documents/${this.selected.id}/attachments/${e.row.id}`)
      .subscribe(b => this.erp.open(b, e.row.fileName));
  }

  upload(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files && input.files[0];
    if (!file) {
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      const data = String(reader.result).split(',')[1];
      this.erp.post(`/documents/${this.selected.id}/attachments`, { fileName: file.name, data }).subscribe(() => {
        this.toastr.success(this.translate.instant('ERP.SAVED'));
        input.value = '';
        this.erp.get(`/documents/${this.selected.id}`).subscribe(d => this.selected = d);
      });
    };
    reader.readAsDataURL(file);
  }
}
