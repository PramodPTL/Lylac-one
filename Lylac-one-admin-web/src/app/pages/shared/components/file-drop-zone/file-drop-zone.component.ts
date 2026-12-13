import {
  Component, ElementRef, EventEmitter, HostBinding, HostListener, Input, Output, ViewChild,
} from '@angular/core';

/**
 * Native drop zone (no library) that replaces ngx-dropzone and the drop area of ngx-awesome-uploader,
 * which cannot run on Angular 16.
 * Click opens the browser file dialog; files can also be dropped on it. Selected files are emitted as File[].
 * Dropped folders are ignored, as before.
 */
@Component({
    selector: 'ngx-file-drop-zone',
    templateUrl: './file-drop-zone.component.html',
    styleUrls: ['./file-drop-zone.component.scss'],
    standalone: false,
})
export class FileDropZoneComponent {
  /** Value for the file input accept attribute (for example '.jpg, .png'). */
  @Input() accept: string;
  @Input() multiple = true;
  @Input() disabled = false;

  @Output() filesSelected = new EventEmitter<File[]>();

  @ViewChild('fileInput', { static: true }) fileInput: ElementRef<HTMLInputElement>;

  @HostBinding('class.ngx-file-drop-zone-hovered') hovered = false;
  @HostBinding('class.ngx-file-drop-zone-disabled') get isDisabled() {
    return this.disabled;
  }

  @HostListener('click')
  openFileDialog() {
    if (this.disabled) {
      return;
    }
    // Reset so selecting the same file twice still fires a change event.
    this.fileInput.nativeElement.value = null;
    this.fileInput.nativeElement.click();
  }

  @HostListener('dragover', ['$event'])
  onDragOver(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    if (!this.disabled) {
      this.hovered = true;
    }
  }

  @HostListener('dragleave', ['$event'])
  onDragLeave(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.hovered = false;
  }

  @HostListener('drop', ['$event'])
  onDrop(event: DragEvent) {
    event.preventDefault();
    event.stopPropagation();
    this.hovered = false;
    if (this.disabled || !event.dataTransfer) {
      return;
    }
    let files: File[] = [];
    const items = event.dataTransfer.items;
    if (items && items.length) {
      Array.from(items).forEach((item) => {
        const entry = item.webkitGetAsEntry ? item.webkitGetAsEntry() : null;
        if (item.kind === 'file' && (!entry || entry.isFile)) {
          const file = item.getAsFile();
          if (file) {
            files.push(file);
          }
        }
      });
    } else {
      files = Array.from(event.dataTransfer.files || []);
    }
    if (!this.multiple) {
      files = files.slice(0, 1);
    }
    this.emit(files);
  }

  onInputChange(input: HTMLInputElement) {
    this.emit(Array.from(input.files || []));
  }

  private emit(files: File[]) {
    if (files.length) {
      this.filesSelected.emit(files);
    }
  }
}
