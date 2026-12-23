import { Component, OnInit } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { CrudService } from '../../shared/services/crud.service';
import { asList } from '../../shared/utils/as-list';

/** Image as returned by GET /v1/private/content/list. */
interface ImageNode {
  id: string;
  name: string;
  dir?: boolean;
  path?: string;
  url?: string;
}

const LIST_URL = '/v1/private/content/list';
const UPLOAD_URL = '/v1/private/content/images/add';
const DOWNLOAD_URL = '/v1/content/images/download';
const RENAME_URL = '/v1/private/content/images/rename';
const DELETE_URL = '/v1/private/content/images/remove';

type UploadStatus = 'queued' | 'uploading' | 'done' | 'failed';

interface UploadItem {
  file: File;
  status: UploadStatus;
}

/**
 * Image file manager. Before Angular 16 this page used ng6-file-man (View Engine only, plus xhook to add the
 * token); it is now built with native elements and HttpClient (the AuthInterceptor adds the token).
 * The requests are the same as ng6-file-man sent:
 * - list:     GET    /v1/private/content/list?parentPath=            (root folder only)
 * - upload:   POST   /v1/private/content/images/add?parentPath=&qquuid=&qqfilename=&qqtotalfilesize=
 *             multipart field "qqfile", one file per request, sent one after another (fine-uploader settings)
 * - download: window.open(<api>/v1/content/images/download?path=<id>)
 * - rename:   POST   /v1/private/content/images/rename?path=<id>&newName=<name>   (empty JSON body)
 * - delete:   DELETE /v1/private/content/images/remove?path=<id>
 */
@Component({
    selector: 'images-table',
    templateUrl: './images.component.html',
    styleUrls: ['./images.component.scss'],
    standalone: false,
})
export class ImagesComponent implements OnInit {
  url = environment.apiUrl;
  loadingList = false;
  processing = false;
  requestFailed = false;

  nodes: ImageNode[] = [];
  selectedNode: ImageNode = null;

  renaming = false;
  newName = '';
  confirmingDelete = false;

  uploadOpen = false;
  uploads: UploadItem[] = [];

  constructor(
    private crudService: CrudService,
    public router: Router,
  ) { }

  get queuedCount(): number {
    return this.uploads.filter((upload) => upload.status === 'queued').length;
  }

  get uploading(): boolean {
    return this.uploads.some((upload) => upload.status === 'uploading');
  }

  ngOnInit() {
    this.refresh();
  }

  refresh() {
    this.loadingList = true;
    this.crudService.get(LIST_URL, new HttpParams().set('parentPath', ''))
      .subscribe((data: ImageNode[]) => {
        this.nodes = asList<ImageNode>(data).filter((node) => !node.dir);
        this.loadingList = false;
      }, () => {
        this.loadingList = false;
        this.requestFailed = true;
      });
  }

  select(node: ImageNode) {
    this.selectedNode = node;
    this.renaming = false;
    this.confirmingDelete = false;
  }

  closeSideView() {
    this.selectedNode = null;
    this.renaming = false;
    this.confirmingDelete = false;
  }

  download() {
    window.open(this.url + DOWNLOAD_URL + '?path=' + this.selectedNode.id, '_blank');
  }

  startRename() {
    this.newName = this.selectedNode.name;
    this.confirmingDelete = false;
    this.renaming = true;
  }

  canRename(): boolean {
    return !!this.newName && this.newName.length > 0 && this.newName !== this.selectedNode.name;
  }

  rename() {
    if (!this.canRename()) {
      return;
    }
    const params = new HttpParams().append('path', this.selectedNode.id + '').append('newName', this.newName);
    this.sideEffect(this.crudService.post(RENAME_URL, {}, { params }));
  }

  askDelete() {
    this.renaming = false;
    this.confirmingDelete = true;
  }

  remove() {
    const params = new HttpParams().append('path', this.selectedNode.id + '');
    this.sideEffect(this.crudService.delete(DELETE_URL, { params }));
  }

  openUpload() {
    this.uploadOpen = true;
  }

  closeUpload() {
    this.uploadOpen = false;
    this.uploads = [];
  }

  addFiles(files: File[]) {
    files.forEach((file) => this.uploads.push({ file, status: 'queued' }));
  }

  removeUpload(item: UploadItem) {
    this.uploads = this.uploads.filter((upload) => upload !== item);
  }

  /** Uploads the queued files one at a time; reloads the list when at least one upload succeeded. */
  uploadFiles() {
    const queue = this.uploads.filter((upload) => upload.status === 'queued');
    let succeeded = 0;
    const next = (index: number) => {
      if (index >= queue.length) {
        if (succeeded > 0) {
          this.refresh();
        }
        return;
      }
      const item = queue[index];
      item.status = 'uploading';
      const formData = new FormData();
      formData.append('qqfile', item.file, item.file.name);
      const params = new HttpParams()
        .set('parentPath', '')
        .set('qquuid', this.uuid())
        .set('qqfilename', item.file.name)
        .set('qqtotalfilesize', item.file.size + '');
      this.crudService.post(UPLOAD_URL, formData, { params })
        .subscribe(() => {
          item.status = 'done';
          succeeded++;
          next(index + 1);
        }, () => {
          item.status = 'failed';
          next(index + 1);
        });
    };
    next(0);
  }

  /** Retry button of a failed file: uploads it again straight away, as fine-uploader's retry did. */
  retryUpload(item: UploadItem) {
    item.status = 'queued';
    if (!this.uploading) {
      this.uploadFiles();
    }
  }

  formatSize(size: number): string {
    if (size < 1024) {
      return size + ' B';
    }
    if (size < 1048576) {
      return (size / 1024).toFixed(1) + ' kB';
    }
    return (size / 1048576).toFixed(1) + ' MB';
  }

  /** Runs rename/delete; on success closes the side view and reloads the list, like ng6-file-man. */
  private sideEffect(request: Observable<any>) {
    this.processing = true;
    this.requestFailed = false;
    request.subscribe(() => {
      this.processing = false;
      this.closeSideView();
      this.refresh();
    }, () => {
      this.processing = false;
      this.requestFailed = true;
    });
  }

  /** RFC 4122 version 4 id, as fine-uploader sent in qquuid. */
  private uuid(): string {
    const bytes = new Uint8Array(16);
    window.crypto.getRandomValues(bytes);
    const hex = Array.from(bytes, (b) => ('0' + b.toString(16)).slice(-2)).join('').split('');
    hex[12] = '4';
    hex[16] = '89ab'[parseInt(hex[16], 16) % 4];
    const id = hex.join('');
    return [id.slice(0, 8), id.slice(8, 12), id.slice(12, 16), id.slice(16, 20), id.slice(20)].join('-');
  }
}
