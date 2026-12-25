import { Component, EventEmitter, Input, Output } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';

import { CrudService } from '../../services/crud.service';
import { checkFile, dimensionWarning, IMAGE_USES, imageSrc } from '../../utils/storefront-images';

/**
 * A category's picture or a brand's logo (storefront plan R1, §12): uploaded to the entity's own
 * picture route, which stores it under a unique name for that store only.
 */
@Component({
  selector: 'ngx-entity-image',
  templateUrl: './entity-image.component.html',
  standalone: false,
})
export class EntityImageComponent {
  /** For example /v1/private/category/12/image. */
  @Input() uploadUrl: string;
  @Input() value: string | null = null;
  @Input() use = 'category';
  @Input() label = '';
  @Input() inputId = 'entity-image';
  @Output() valueChange = new EventEmitter<string>();

  uploading = false;
  error = '';
  warnings: string[] = [];

  constructor(private crud: CrudService, private translate: TranslateService) {}

  get size() {
    return IMAGE_USES[this.use] || IMAGE_USES.category;
  }

  get src(): string {
    return imageSrc(this.value);
  }

  pick(event: Event) {
    const input = event.target as HTMLInputElement;
    const file = input.files && input.files[0];
    input.value = '';
    if (!file || !this.uploadUrl) {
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
      const body = new FormData();
      body.append('file', file);
      this.uploading = true;
      this.crud.post(this.uploadUrl, body).subscribe({
        next: answer => {
          this.uploading = false;
          this.value = answer?.path || null;
          this.valueChange.emit(this.value || '');
        },
        error: failure => {
          this.uploading = false;
          this.error = failure?.error?.message || this.translate.instant('STOREFRONT.IMAGE_FAILED');
        },
      });
    });
  }
}
