import { Component } from '@angular/core';
import { ComponentFixture, fakeAsync, TestBed, tick } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { NbDialogService, NbThemeModule } from '@nebular/theme';
import { TranslateModule } from '@ngx-translate/core';
import { of } from 'rxjs';

import { ConfirmService } from './confirm-dialog/confirm.service';
import { DataTableComponent } from './data-table/data-table.component';
import { FilterBarComponent } from './filter-bar/filter-bar.component';
import { PageHeaderComponent } from './page-header/page-header.component';
import { SharedUiModule } from './shared-ui.module';
import { StatCardComponent } from './stat-card/stat-card.component';
import { StatusBadgeComponent } from './status-badge/status-badge.component';
import { SwitchComponent } from './switch/switch.component';

@Component({
  template: `
    <ngx-data-table [columns]="columns" [rows]="rows" [rowLink]="link" [failed]="failed"
      [page]="2" [perPage]="2" [total]="5" (pageChange)="page = $event" (retry)="retried = true"
      [sort]="sort" [direction]="direction" [pageSizes]="sizes" (sortChange)="sorted = $event"
      (perPageChange)="size = $event">
      <ng-template ngxCell="name" let-row>«{{ row.name }}»</ng-template>
    </ngx-data-table>`,
  standalone: false,
})
class TableHostComponent {
  columns = [
    { key: 'id', title: 'ID' }, { key: 'name', title: 'NAME', sort: 'name' },
    { key: 'price', title: 'PRICE', type: 'money', sort: 'price' },
  ];
  sort: string | null = 'name';
  direction: 'asc' | 'desc' | null = 'asc';
  sizes: number[] = [];
  sorted: any = null;
  size = 0;
  rows: any = [{ id: 7, name: 'Dolo', price: 30 }, { id: 8, name: 'Crocin', price: 1200.5 }];
  failed = false;
  page = 0;
  retried = false;
  link = (row: any) => ['/orders', row.id];
}

describe('shared UI', () => {
  const dialogs = jasmine.createSpyObj('NbDialogService', ['open']);

  beforeEach(() => TestBed.configureTestingModule({
    declarations: [TableHostComponent],
    imports: [NbThemeModule.forRoot(), TranslateModule.forRoot(), SharedUiModule],
    providers: [provideRouter([]), { provide: NbDialogService, useValue: dialogs }],
  }));

  const text = (f: ComponentFixture<unknown>) => (f.nativeElement as HTMLElement).textContent;
  const all = (f: ComponentFixture<unknown>, css: string) =>
    [...(f.nativeElement as HTMLElement).querySelectorAll<HTMLElement>(css)];

  it('shows the Yes of a marked column as a badge, and No as plain text', () => {
    const fixture = TestBed.createComponent(DataTableComponent);
    fixture.componentRef.setInput('columns', [{ key: 'low', title: 'LOW', type: 'bool', yesTone: 'pending' }]);
    fixture.componentRef.setInput('rows', [{ low: true }, { low: false }]);
    fixture.detectChanges();
    expect(all(fixture, 'td').map(cell => cell.textContent.trim())).toEqual(['UI.YES', 'UI.NO']);
    expect(all(fixture, '.ly-badge-pending').length).toBe(1);
  });

  it('colours a badge by its tone, neutral when none is given', () => {
    const fixture = TestBed.createComponent(StatusBadgeComponent);
    fixture.componentRef.setInput('label', 'New');
    fixture.componentRef.setInput('tone', 'info');
    fixture.detectChanges();
    expect(all(fixture, '.ly-badge-info').length).toBe(1);
    fixture.componentRef.setInput('tone', undefined);
    fixture.detectChanges();
    expect(all(fixture, '.ly-badge-neutral').length).toBe(1);
  });

  it('names the browser tab after the screen, and gives the name back', () => {
    const fixture = TestBed.createComponent(PageHeaderComponent);
    fixture.componentRef.setInput('heading', 'Orders');
    fixture.detectChanges();
    expect(document.title).toBe('Orders - Lylac-One admin');
    fixture.destroy();
    expect(document.title).toBe('Lylac-One admin');
  });

  describe('data table', () => {
    let fixture: ComponentFixture<TableHostComponent>;
    beforeEach(() => {
      fixture = TestBed.createComponent(TableHostComponent);
      fixture.detectChanges();
    });

    it('shows own cell content, money and a keyboard link per row', () => {
      expect(text(fixture)).toContain('«Dolo»');
      expect(text(fixture)).toContain('1,200.50');
      expect(all(fixture, 'td a').map(a => a.getAttribute('href'))).toEqual(['/orders/7', '/orders/8']);
    });

    it('opens the row from a click outside its link', () => {
      const navigate = spyOn(TestBed.inject(Router), 'navigate');
      all(fixture, 'tbody tr')[1].querySelectorAll('td')[2].click();
      expect(navigate).toHaveBeenCalledOnceWith(['/orders', 8], { queryParams: undefined });
    });

    it('asks the parent for the next page and stops at the last one', () => {
      const button = (label: string) => all(fixture, '.ly-pager button')
        .find(b => (b.textContent || '').includes(label)
          || b.getAttribute('aria-label') === label) as HTMLButtonElement;
      button('UI.NEXT').click();
      expect(fixture.componentInstance.page).toBe(3);
      button('UI.PREVIOUS').click();
      expect(fixture.componentInstance.page).toBe(1);
      button('UI.LAST_PAGE').click();
      expect(fixture.componentInstance.page).toBe(3);
      button('UI.FIRST_PAGE').click();
      expect(fixture.componentInstance.page).toBe(1);

      const table = new DataTableComponent(null);
      Object.assign(table, { page: 3, perPage: 2, total: 5 });
      expect([table.from, table.to, table.pages]).toEqual([5, 5, 3]);
    });

    it('sorts by a column title, flipping the sorted one, and marks it for screen readers', () => {
      const headers = all(fixture, 'th');
      expect(headers.map(h => h.getAttribute('aria-sort'))).toEqual([null, 'ascending', 'none']);
      expect(headers[0].querySelector('button')).toBeNull();
      (headers[1].querySelector('button') as HTMLButtonElement).click();
      expect(fixture.componentInstance.sorted).toEqual({ sort: 'name', direction: 'desc' });
      (headers[2].querySelector('button') as HTMLButtonElement).click();
      expect(fixture.componentInstance.sorted).toEqual({ sort: 'price', direction: 'asc' });
    });

    it('offers page sizes when it is given some', () => {
      expect(all(fixture, '.ly-page-size select').length).toBe(0);
      fixture.componentInstance.sizes = [2, 10];
      fixture.changeDetectorRef.markForCheck();
      fixture.detectChanges();
      const select = all(fixture, '.ly-page-size select')[0] as HTMLSelectElement;
      select.value = '10';
      select.dispatchEvent(new Event('change'));
      expect(fixture.componentInstance.size).toBe(10);
    });

    it('shows the empty state for no rows, also when they are not a list', () => {
      fixture.componentInstance.rows = { message: 'x' };
      fixture.changeDetectorRef.markForCheck();
      fixture.detectChanges();
      expect(all(fixture, 'ngx-empty-state').length).toBe(1);
      expect(all(fixture, 'table').length).toBe(0);
    });

    it('offers to try again after a failure', () => {
      fixture.componentInstance.failed = true;
      fixture.changeDetectorRef.markForCheck();
      fixture.detectChanges();
      all(fixture, 'ngx-error-state button')[0].click();
      expect(fixture.componentInstance.retried).toBeTrue();
    });

    it('tells a date from the label of a totals row', () => {
      const table = new DataTableComponent(null);
      expect(table.isDate('2026-12-23')).toBeTrue();
      expect(table.isDate(null)).toBeTrue();
      expect(table.isDate('Total')).toBeFalse();
    });
  });

  describe('filter bar', () => {
    it('waits for a pause in typing, then clears everything at once', fakeAsync(() => {
      const fixture = TestBed.createComponent(FilterBarComponent);
      const bar = fixture.componentInstance;
      const searches: string[] = [];
      let cleared = 0;
      bar.searchLabel = 'Search';
      bar.searchChange.subscribe(t => searches.push(t));
      bar.cleared.subscribe(() => cleared++);
      fixture.detectChanges();

      bar.type('do');
      bar.type('dolo ');
      tick(400);
      expect(searches).toEqual(['dolo']);

      bar.choose('brand', '4');
      expect(bar.active).toBeTrue();
      bar.clear();
      tick(400);
      expect([bar.active, cleared, searches.length]).toEqual([false, 1, 1]);
      fixture.destroy();
    }));

    it('sends a chosen day under its own key', () => {
      const fixture = TestBed.createComponent(FilterBarComponent);
      const bar = fixture.componentInstance;
      const changes: Record<string, string>[] = [];
      bar.dates = [{ key: 'from', label: 'From' }];
      bar.valuesChange.subscribe(v => changes.push(v));
      fixture.detectChanges();
      const input = all(fixture, '.ly-date input')[0] as HTMLInputElement;
      input.value = '2026-12-01';
      input.dispatchEvent(new Event('change'));
      expect(changes).toEqual([{ from: '2026-12-01' }]);
      expect(bar.active).toBeTrue();
    });
  });

  it('a stat card shows a dash until there is a number, and keeps zero', () => {
    const fixture = TestBed.createComponent(StatCardComponent);
    fixture.componentInstance.label = 'New';
    fixture.detectChanges();
    expect(text(fixture)).toContain('–');
    fixture.componentRef.setInput('value', 0);
    fixture.detectChanges();
    expect(text(fixture)).toContain('0');
  });

  it('a confirmation is true only for the action button', () => {
    const answers: boolean[] = [];
    [true, false, undefined].forEach(answer => {
      dialogs.open.and.returnValue({ onClose: of(answer) });
      TestBed.inject(ConfirmService).ask({ heading: 'H', text: 'T', confirm: 'OK' }).subscribe(a => answers.push(a));
    });
    expect(answers).toEqual([true, false, false]);
  });

  it('switch asks for the other value and moves only when the parent says so', () => {
    const fixture = TestBed.createComponent(SwitchComponent);
    const asked: boolean[] = [];
    fixture.componentInstance.toggled.subscribe(value => asked.push(value));
    fixture.componentRef.setInput('checked', true);
    fixture.detectChanges();
    const [box] = all(fixture, 'input') as HTMLInputElement[];
    box.click();
    expect([asked, box.checked]).toEqual([[false], true]);
    fixture.componentRef.setInput('checked', false);
    fixture.detectChanges();
    expect(box.checked).toBeFalse();
  });
});
