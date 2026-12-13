import { Component, HostListener, Input } from '@angular/core';
import { NbDialogRef } from '@nebular/theme';

export interface ImagePreviewItem {
  src: string;
  caption?: string;
}

/**
 * Image preview opened with NbDialogService; replaces ngx-lightbox, which cannot run on Angular 16.
 * Shows one image with its caption, with previous/next buttons and arrow keys
 * (no wrap-around, as in the ngx-lightbox defaults).
 * Usage: dialogService.open(ImagePreviewDialogComponent, { context: { albums, index } }).
 */
@Component({
    selector: 'ngx-image-preview-dialog',
    templateUrl: './image-preview-dialog.component.html',
    styleUrls: ['./image-preview-dialog.component.scss'],
    standalone: false,
})
export class ImagePreviewDialogComponent {
  @Input() albums: ImagePreviewItem[] = [];
  @Input() index = 0;

  constructor(protected ref: NbDialogRef<ImagePreviewDialogComponent>) { }

  get current(): ImagePreviewItem {
    return this.albums && this.albums[this.index];
  }

  @HostListener('document:keydown.arrowleft')
  onLeft() {
    this.previous();
  }

  @HostListener('document:keydown.arrowright')
  onRight() {
    this.next();
  }

  previous() {
    if (this.index > 0) {
      this.index--;
    }
  }

  next() {
    if (this.albums && this.index < this.albums.length - 1) {
      this.index++;
    }
  }

  close() {
    this.ref.close();
  }
}
