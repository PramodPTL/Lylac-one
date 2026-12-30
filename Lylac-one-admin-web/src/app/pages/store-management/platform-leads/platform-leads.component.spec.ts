import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule } from '../../../../testing/admin-testing';
import { CrudService } from '../../shared/services/crud.service';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { PharmacyLead, PlatformLeadsComponent } from './platform-leads.component';

describe('PlatformLeadsComponent', () => {
  let crud: jasmine.SpyObj<CrudService>;
  let toastr: jasmine.SpyObj<ToastrService>;
  let fixture: ComponentFixture<PlatformLeadsComponent>;

  const lead: PharmacyLead = {
    id: 7, name: 'Asha', pharmacyName: 'Test Medicals', city: 'Pune', phone: '9000000001', bestTime: 'MORNING',
    status: 'NEW', note: null, createdAt: '2026-12-31T05:00:00Z',
  };
  const open = () => {
    TestBed.configureTestingModule(adminTestingModule(PlatformLeadsComponent, {
      imports: [RouterModule, SharedUiModule, NbEvaIconsModule],
      providers: [{ provide: CrudService, useValue: crud }, { provide: ToastrService, useValue: toastr }],
    }));
    fixture = TestBed.createComponent(PlatformLeadsComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  };

  beforeEach(() => {
    crud = jasmine.createSpyObj('CrudService', { get: of({ leads: [lead], recordsTotal: 1 }), patch: of(lead) });
    toastr = jasmine.createSpyObj('ToastrService', ['success', 'error']);
  });

  it('lists the requests with who to call and when', () => {
    open();
    expect(crud.get).toHaveBeenCalledWith('/v1/private/platform/leads', { page: 0, count: 20 });
    const row = fixture.nativeElement.querySelector('tbody').textContent;
    ['Test Medicals', 'Asha', 'Pune', '9000000001', 'LEADS.TIME_MORNING', 'LEADS.STATUS_NEW']
      .forEach(text => expect(row).toContain(text));
  });

  it('filters by status from the first page', () => {
    const page = open();
    page.page = 3;
    page.status = 'JOINED';
    page.load(1);
    expect(crud.get).toHaveBeenCalledWith('/v1/private/platform/leads', { page: 0, count: 20, status: 'JOINED' });
  });

  it('goes back to the last page when the one shown has emptied', () => {
    const page = open();
    crud.get.and.returnValues(of({ leads: [], recordsTotal: 20 }), of({ leads: [lead], recordsTotal: 20 }));
    page.load(2);
    expect(page.page).toBe(1);
    expect(page.leads.length).toBe(1);
  });

  it('saves the status and the note, then reads the list again', () => {
    const page = open();
    page.edit(lead);
    expect(page.dirty).toBeFalse();
    page.form = { status: 'CONTACTED', note: 'Call again on Friday' };
    expect(page.dirty).toBeTrue();
    page.save();
    expect(crud.patch).toHaveBeenCalledWith('/v1/private/platform/leads/7',
      { status: 'CONTACTED', note: 'Call again on Friday' });
    expect(page.open).toBeNull();
    expect(crud.get).toHaveBeenCalledTimes(2);
  });

  it('keeps what was typed when saving fails', () => {
    const page = open();
    crud.patch.and.returnValue(throwError(() => new Error('down')));
    page.edit(lead);
    page.form.note = 'Typed';
    page.save();
    expect(page.open).toBe(lead);
    expect(page.form.note).toBe('Typed');
    expect(toastr.error).toHaveBeenCalled();
    page.close();
  });

  it('says so when the list cannot be read', () => {
    crud.get.and.returnValue(throwError(() => new Error('down')));
    expect(open().loadFailed).toBeTrue();
  });
});
