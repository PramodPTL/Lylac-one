import { Component, Input } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { copyLink, markShared, whatsappLink } from '../../../shared/utils/share-link';

/** The store's address, to send to customers. */
@Component({
  selector: 'ngx-share-store',
  templateUrl: './share-store.component.html',
  styleUrls: ['./share-store.component.scss'],
  standalone: false,
})
export class ShareStoreComponent {
  @Input() code: string;
  /** The name customers see now, not the one being typed. */
  @Input() name: string;
  @Input() url: string;

  constructor(private translate: TranslateService, private toastr: ToastrService) { }

  get whatsapp(): string {
    return whatsappLink(this.translate.instant('STOREFRONT.SHARE_MESSAGE', { name: this.name, url: this.url }));
  }

  async copy() {
    if (await copyLink(this.code, this.url)) {
      this.toastr.success(this.translate.instant('SETUP.COPIED'));
    } else {
      this.toastr.error(this.translate.instant('SETUP.COPY_FAILED'));
    }
  }

  sent() {
    markShared(this.code);
  }
}
