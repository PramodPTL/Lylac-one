import {
  Component,
  EventEmitter,
  Input,
  OnChanges,
  OnInit,
  Output,
  SimpleChanges,
  ViewChild,
} from '@angular/core';

import { CdkDropListGroup, CdkDragEnter, CdkDropList, CdkDragDrop, moveItemInArray } from '@angular/cdk/drag-drop';

import { ToastrService } from 'ngx-toastr';
import { TranslateService } from '@ngx-translate/core';
import { HttpClient, HttpErrorResponse, HttpEventType, HttpRequest } from '@angular/common/http';
import { Observable, of } from 'rxjs';
import { delay, map } from 'rxjs/operators';
import { Image } from '../../../shared/models/image';
import { StoreService } from '../../../store-management/services/store.service';
import { ViewportRuler } from '@angular/cdk/overlay';
import { UserService } from '../../../../@core/mock/users.service';

/**
 * File picked in the uploader. Before Angular 16 this came from ngx-awesome-uploader (FilePreviewModel);
 * the uploader is now a native drop zone and keeps the same fields.
 */
export interface FilePreviewModel {
  file: File;
  fileName: string;
  uploadResponse?: any;
}

/** Validation error codes, the same values ngx-awesome-uploader emitted (pages translate them as COMMON.<code>). */
export interface ValidationError {
  file: File;
  error: 'FILE_MAX_SIZE' | 'FILE_MAX_COUNT' | 'EXTENSIONS';
}

@Component({
    selector: 'ngx-image-uploading',
    templateUrl: './image-uploading.component.html',
    styleUrls: ['./image-uploading.component.scss'],
    standalone: false,
})
export class ImageUploadingComponent implements OnInit {
  @ViewChild(CdkDropListGroup) listGroup: CdkDropListGroup<CdkDropList>;
  @ViewChild(CdkDropList) placeholder: CdkDropList;


  //accept add api with params

  //send add and remove api with params
  //

  //an array of image path
  @Input() images;
  //url to be used when adding
  @Input() addImageUrl;
  //url to be used when deleting
  @Input() deleteImageUrl;

  @Output() remove = new EventEmitter<string>();
  @Output() update = new EventEmitter<any>();
  @Output() error = new EventEmitter<string>();
  @Output() success = new EventEmitter<string>();
  @Output() fileAdded = new EventEmitter<any>();

  // imageList: Image[] = [];

  addUrl;
  removeUrl;
  maxSize = 10485760;
  details = true;
  timer: any;

  // Upload rules that were set on <ngx-awesome-uploader> before Angular 16.
  readonly fileMaxCount = 10;
  readonly fileMaxSizeMb = 4;
  readonly fileExtensions = ['jpg', 'jpeg', 'png', 'gif', 'webp'];
  readonly accept = '.jpg, .png, .gif, .webp, .jpeg';

  public target: CdkDropList;
  public targetIndex: number;
  public source: CdkDropList;
  public sourceIndex: number;
  public activeContainer;
  /** Files accepted so far; like ngx-awesome-uploader, the max count applies to all files added on this page. */
  private addedFiles: FilePreviewModel[] = [];
  // public items: Array<number> = Array(10)
  //   .fill(0)
  //   .map((_, i) => i + 1);

  constructor(
    private toastr: ToastrService,
    private translate: TranslateService,
    private http: HttpClient,
    private storeService: UserService,
    private viewportRuler: ViewportRuler,
  ) {
    this.target = null;
    this.source = null;
  }


  ngOnInit() {
    this.addUrl = this.addImageUrl;
  }

  /**
   * Validates and uploads the picked files with the same rules and order as ngx-awesome-uploader:
   * max count for the whole batch first, then extensions (the batch is rejected on the first bad file),
   * then size per file; each accepted file is uploaded straight away as multipart field "file" to addImageUrl.
   */
  onFilesSelected(files: File[]) {
    if (this.fileMaxCount < this.addedFiles.length + files.length) {
      this.onValidationError({ file: null, error: 'FILE_MAX_COUNT' });
      return;
    }
    const allowed = this.fileExtensions.map((ext) => ext.toLowerCase());
    const isValidExtension = (file: File) => {
      const extension = file.name.split('.').pop().toLowerCase();
      if (allowed.indexOf(extension) === -1) {
        this.onValidationError({ file, error: 'EXTENSIONS' });
        return false;
      }
      return true;
    };
    if (!files.every(isValidExtension)) {
      return;
    }
    files.forEach((file) => {
      if (file.size / 1048576 < this.fileMaxSizeMb) {
        const fileItem: FilePreviewModel = { file, fileName: file.name };
        this.addedFiles.push(fileItem);
        this.onFileAdded(fileItem);
        this.uploadFile(fileItem);
      } else {
        this.onValidationError({ file, error: 'FILE_MAX_SIZE' });
      }
    });
  }

  public itemTrackBy(item) {
    return item.id;
  }

  ngAfterViewInit() {
    const phElement = this.placeholder.element.nativeElement;

    phElement.style.display = 'none';
    phElement.parentElement.removeChild(phElement);
  }

  dropListDropped() {
    if (!this.target) {
      return;
    }

    const phElement = this.placeholder.element.nativeElement;
    const parent = phElement.parentElement;

    phElement.style.display = 'none';

    parent.removeChild(phElement);
    parent.appendChild(phElement);
    parent.insertBefore(
      this.source.element.nativeElement,
      parent.children[this.sourceIndex],
    );

    this.target = null;
    this.source = null;
    this.activeContainer = null;

    if (this.sourceIndex !== this.targetIndex) {
      moveItemInArray(this.images, this.sourceIndex, this.targetIndex);
    }
  }

  cdkDropListEntered(e: CdkDragEnter) {
    const drag = e.item;
    const drop = e.container;

    if (drop === this.placeholder) {
      return true;
    }

    const phElement = this.placeholder.element.nativeElement;
    const sourceElement = drag.dropContainer.element.nativeElement;
    const dropElement = drop.element.nativeElement;

    sourceElement.style.backgroundColor = 'transparent';

    console.log(phElement.getBoundingClientRect());
    console.log(sourceElement.getBoundingClientRect());
    console.log(dropElement.getBoundingClientRect());

    const dragIndex = __indexOf(
      dropElement.parentElement.children,
      this.source ? phElement : sourceElement,
    );
    const dropIndex = __indexOf(
      dropElement.parentElement.children,
      dropElement,
    );

    console.log('drag::', dragIndex, dropIndex);
    let newObj = { 'id': this.images[dragIndex].id, 'position': dropIndex + 1 };
    this.update.emit(newObj);


    if (!this.source) {
      this.sourceIndex = dragIndex;
      this.source = drag.dropContainer;

      phElement.style.width = dropElement.clientWidth / 2 + 'px';
      phElement.style.height = dropElement.clientHeight + 'px';
      console.log('dCont', sourceElement.clientWidth);
      console.log('ph', phElement.style.width, phElement.style.height);

      sourceElement.parentElement.removeChild(sourceElement);
    }

    this.targetIndex = dropIndex;
    this.target = drop;

    phElement.style.display = '';
    dropElement.parentElement.insertBefore(
      phElement,
      dropIndex > dragIndex ? dropElement.nextSibling : dropElement,
    );

    requestAnimationFrame(() => {
      this.placeholder._dropListRef.enter(
        drag._dragRef,
        drag.element.nativeElement.offsetLeft,
        drag.element.nativeElement.offsetTop,
      );
    });
  }

  // refreshGrid() {
  //   this.imageList = this.images;
  // }

  onUploadError(file: FilePreviewModel) { }



  errorImage(code) {
    console.log('Error image ' + code);
    this.error.emit(code);

    //hide upload status
  }

  removeImage(image) {
    this.remove.emit(image.id);
  }

  // updateImage(index, id) {
  //   console.log("id::", id);
  //   let newObj = { "previousIndex": index + 1, "currentIndex": id.id }
  //   this.update.emit(newObj)
  // }

  public onValidationError(error: ValidationError): void {
    this.errorImage(error.error);
  }

  public onChangeimage(e: any): void {
    console.log('function==>', e);

  }

  public onUploadSuccess(e: FilePreviewModel): void {
    var me = this;
    this.timer = setTimeout(() => {
      me.success.emit(e.fileName);
      me.details = false;
    }, 2000);
  }

  /* remove success */
  public onRemoveSuccess(e: FilePreviewModel) {
    console.log('Remove');
    console.log(e);
  }

  public onFileAdded(file: FilePreviewModel) {
    console.log('File added ', file);
    this.fileAdded.emit(true);
    clearTimeout(this.timer);
  }

  private uploadFile(fileItem: FilePreviewModel) {
    if (!this.addUrl) {
      console.warn('no upload url was provided');
      return;
    }
    const form = new FormData();
    form.append('file', fileItem.file);
    const req = new HttpRequest('POST', this.addUrl, form, { reportProgress: true });
    this.http.request(req).subscribe((res) => {
      if (res.type === HttpEventType.Response) {
        this.onUploadSuccess({ ...fileItem, uploadResponse: res.body });
      }
    }, () => {
      this.onUploadError(fileItem);
    });
  }
}

function __indexOf(collection, node) {
  return Array.prototype.indexOf.call(collection, node);
}
