import { Component, EventEmitter, Input, Output } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';

import { CrudService } from '../../../shared/services/crud.service';
import { checkFile, dimensionWarning, IMAGE_USES, imagePath, imageSrc } from '../../../shared/utils/storefront-images';

/**
 * Upload a picture or choose one of the store's pictures (storefront plan §12). The value is the
 * path the server serves it at, not a full web address, so moving host does not break it.
 */
@Component({
  selector: 'ngx-image-picker',
  templateUrl: './image-picker.component.html',
  styleUrls: ['./image-picker.component.scss'],
  standalone: false,
})
export class ImagePickerComponent {
  @Input() value = '';
  @Input() storeCode: string;
  @Input() use = 'hero';
  @Input() label = '';
  @Input() inputId = 'image';
  @Output() valueChange = new EventEmitter<string>();

  uploading = false;
  error = '';
  warnings: string[] = [];
  browsing = false;
  loadingList = false;
  storeImages: string[] = [];

  constructor(private crud: CrudService, private translate: TranslateService) {}

  get size() {
    return IMAGE_USES[this.use] || IMAGE_USES.hero;
  }

  src(value: string): string {
    return imageSrc(value);
  }

  pick(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files && input.files[0];
    input.value = '';
    if (!file) {
      return;
    }
    const check = checkFile(file, this.use);
    this.error = check.error ? this.translate.instant('STOREFRONT.' + check.error) : '';
    this.warnings = check.warnings.map(key => this.translate.instant('STOREFRONT.' + key));
    if (check.error) {
      return;
    }
    dimensionWarning(file, this.use).then(warning => {
      if (warning && !window.confirm(this.translate.instant('STOREFRONT.IMAGE_DIMENSIONS', warning))) {
        return;
      }
      this.upload(file);
    });
  }


  browse() {
    this.browsing = !this.browsing;
    if (!this.browsing || this.storeImages.length) {
      return;
    }
    this.loadingList = true;
    this.crud.get('/v1/content/images', { store: this.storeCode }).subscribe({
      next: folder => {
        this.storeImages = (folder?.content || [])
          .map((image: { name?: string }) => image?.name)
          .filter((name: string | undefined) => !!name)
          .map((name: string) => imagePath(this.storeCode, name));
        this.loadingList = false;
      },
      error: () => {
        this.loadingList = false;
      },
    });
  }

  set(path: string) {
    this.value = path;
    this.browsing = false;
    this.valueChange.emit(path);
  }

  clear() {
    this.set('');
  }

  private upload(file: File) {
    const body = new FormData();
    body.append('qqfile', file);
    body.append('qquuid', String(Date.now()));
    body.append('qqfilename', file.name);
    this.uploading = true;
    this.crud.post(`/v1/private/content/images/add?store=${encodeURIComponent(this.storeCode)}`, body).subscribe({
      next: status => {
        this.uploading = false;
        if (status && status.success !== false && status.path) {
          this.set(status.path);
        } else {
          this.error = status?.error || this.translate.instant('STOREFRONT.IMAGE_FAILED');
        }
      },
      error: failure => {
        this.uploading = false;
        this.error = failure?.error?.message || this.translate.instant('STOREFRONT.IMAGE_FAILED');
      },
    });
  }
}
