import { Component, ContentChild, EventEmitter, Input, Output, TemplateRef } from '@angular/core';
import { CdkDragDrop } from '@angular/cdk/drag-drop';

export interface PickListMoveEvent {
  items: any[];
}

/**
 * Two-list picker that replaces the PrimeNG p-pickList used before Angular 16.
 * It keeps the same inputs, outputs and in-place list updates:
 * - click selects an item (Ctrl/Cmd+click adds to the selection), double-click moves it;
 * - the buttons move the selection or all visible (filtered) items;
 * - items can be dragged between the two lists;
 * - each move emits { items } on the matching output.
 */
@Component({
    selector: 'ngx-pick-list',
    templateUrl: './pick-list.component.html',
    styleUrls: ['./pick-list.component.scss'],
    standalone: false,
})
export class PickListComponent {
  @Input() source: any[] = [];
  @Input() target: any[] = [];
  @Input() sourceHeader: string;
  @Input() targetHeader: string;
  @Input() sourceFilterPlaceholder: string;
  @Input() targetFilterPlaceholder: string;
  /** Field (dot path allowed) that the filter inputs search in. */
  @Input() filterBy: string;
  @Input() disabled = false;
  @Input() dragdrop = true;

  @Output() moveToTarget = new EventEmitter<PickListMoveEvent>();
  @Output() moveToSource = new EventEmitter<PickListMoveEvent>();
  @Output() moveAllToTarget = new EventEmitter<PickListMoveEvent>();
  @Output() moveAllToSource = new EventEmitter<PickListMoveEvent>();

  @ContentChild(TemplateRef) itemTemplate: TemplateRef<any>;

  sourceFilter = '';
  targetFilter = '';
  selectedSource: any[] = [];
  selectedTarget: any[] = [];

  visible(list: any[], filter: string): any[] {
    if (!list) {
      return [];
    }
    const query = (filter || '').trim().toLowerCase();
    if (!query || !this.filterBy) {
      return list;
    }
    return list.filter(item => {
      const value = this.resolveField(item, this.filterBy);
      return value !== null && value !== undefined && String(value).toLowerCase().includes(query);
    });
  }

  isSelected(item: any, selection: any[]): boolean {
    return selection.indexOf(item) !== -1;
  }

  onItemClick(event: MouseEvent, item: any, selection: any[]) {
    if (this.disabled) {
      return;
    }
    const index = selection.indexOf(item);
    const multi = event.ctrlKey || event.metaKey;
    if (multi) {
      if (index === -1) {
        selection.push(item);
      } else {
        selection.splice(index, 1);
      }
    } else {
      const alreadyOnlySelected = index !== -1 && selection.length === 1;
      selection.length = 0;
      if (!alreadyOnlySelected) {
        selection.push(item);
      }
    }
  }

  onSourceDblClick(item: any) {
    if (!this.disabled) {
      this.transfer([item], this.source, this.target, this.moveToTarget);
    }
  }

  onTargetDblClick(item: any) {
    if (!this.disabled) {
      this.transfer([item], this.target, this.source, this.moveToSource);
    }
  }

  moveRight() {
    this.transfer([...this.selectedSource], this.source, this.target, this.moveToTarget);
  }

  moveAllRight() {
    this.transfer([...this.visible(this.source, this.sourceFilter)], this.source, this.target, this.moveAllToTarget);
  }

  moveLeft() {
    this.transfer([...this.selectedTarget], this.target, this.source, this.moveToSource);
  }

  moveAllLeft() {
    this.transfer([...this.visible(this.target, this.targetFilter)], this.target, this.source, this.moveAllToSource);
  }

  onDrop(event: CdkDragDrop<any[]>, toTarget: boolean) {
    if (this.disabled || event.previousContainer === event.container) {
      return;
    }
    const item = event.item.data;
    if (toTarget) {
      this.transfer([item], this.source, this.target, this.moveToTarget);
    } else {
      this.transfer([item], this.target, this.source, this.moveToSource);
    }
  }

  private transfer(items: any[], from: any[], to: any[], emitter: EventEmitter<PickListMoveEvent>) {
    if (this.disabled || !items.length) {
      return;
    }
    items.forEach(item => {
      const index = from.indexOf(item);
      if (index !== -1) {
        from.splice(index, 1);
        to.push(item);
      }
    });
    this.selectedSource.length = 0;
    this.selectedTarget.length = 0;
    emitter.emit({ items });
  }

  private resolveField(item: any, path: string): any {
    return path.split('.').reduce((value, key) => (value === null || value === undefined ? value : value[key]), item);
  }
}
