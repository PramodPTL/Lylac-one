import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';
import { NbEvaIconsModule } from '@nebular/eva-icons';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule } from '../../../../testing/admin-testing';
import { CrudService } from '../../shared/services/crud.service';
import { SharedUiModule } from '../../shared/ui/shared-ui.module';
import { PlatformSupportComponent, SupportTicket } from './platform-support.component';

describe('PlatformSupportComponent', () => {
  let crud: jasmine.SpyObj<CrudService>;
  let toastr: jasmine.SpyObj<ToastrService>;
  let fixture: ComponentFixture<PlatformSupportComponent>;

  const listed: SupportTicket = {
    id: 9, number: 'LY-7KQ4M2XB', audience: 'CUSTOMER', topic: 'ORDER', status: 'NEW', name: 'Asha', phone: '9000000001',
    createdAt: '2026-12-31T05:00:00Z', acknowledgeBy: '2027-01-02T05:00:00Z', acknowledgeLate: true,
    resolveBy: '2027-01-31T05:00:00Z', resolveLate: false, message: null, entries: [],
  };
  const full: SupportTicket = { ...listed, message: 'My strip was broken' };
  const url = '/v1/private/platform/support/tickets';

  const start = (ticket = full) => {
    crud.get.and.callFake((path: string) => of(path === url ? { tickets: [listed], recordsTotal: 1 } : ticket));
    TestBed.configureTestingModule(adminTestingModule(PlatformSupportComponent, {
      imports: [RouterModule, SharedUiModule, NbEvaIconsModule],
      providers: [{ provide: CrudService, useValue: crud }, { provide: ToastrService, useValue: toastr }],
    }));
    fixture = TestBed.createComponent(PlatformSupportComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  };

  beforeEach(() => {
    crud = jasmine.createSpyObj('CrudService', { get: of({}), patch: of({ ...full, status: 'IN_PROGRESS' }) });
    toastr = jasmine.createSpyObj('ToastrService', ['success', 'error']);
  });

  it('opens with the tickets that are not resolved, and both deadlines', () => {
    start();
    expect(crud.get).toHaveBeenCalledWith(url, { page: 0, count: 20, status: 'OPEN' });
    const row = fixture.nativeElement.querySelector('tbody');
    ['LY-7KQ4M2XB', 'SUPPORT.TOPIC_ORDER', 'SUPPORT.STATUS_NEW', 'SUPPORT.ANSWER_BY', 'SUPPORT.RESOLVE_BY']
      .forEach(text => expect(row.textContent).toContain(text));
    expect(row.querySelectorAll('.ly-late').length).toBe(1);
  });

  it('asks for all tickets without a status', () => {
    const page = start();
    page.status = '';
    page.load(1);
    expect(crud.get).toHaveBeenCalledWith(url, { page: 0, count: 20 });
  });

  it('reads the ticket before it opens it', () => {
    const page = start();
    page.read(listed);
    expect(crud.get).toHaveBeenCalledWith(`${url}/9`);
    expect(page.open.message).toBe('My strip was broken');
    expect(page.dirty).toBeFalse();
    page.close();
  });

  it('sends only what was filled in', () => {
    const page = start();
    page.read(listed);
    page.save();
    expect(crud.patch).not.toHaveBeenCalled();
    page.form.reply = ' We asked the pharmacy. ';
    page.save();
    expect(crud.patch).toHaveBeenCalledWith(`${url}/9`, { reply: 'We asked the pharmacy.' });
    expect(page.form).toEqual({ status: 'IN_PROGRESS', reply: '', note: '' });
    page.close();
  });

  it('does not offer New for a ticket that was taken on', () => {
    const page = start({ ...full, status: 'WAITING' });
    page.read(listed);
    expect(page.choices).toEqual(['IN_PROGRESS', 'WAITING', 'RESOLVED']);
    page.close();
  });

  it('keeps the answer when it could not be saved', () => {
    const page = start();
    crud.patch.and.returnValue(throwError(() => new Error('down')));
    page.read(listed);
    page.form.reply = 'Typed';
    page.save();
    expect(page.form.reply).toBe('Typed');
    expect(toastr.error).toHaveBeenCalled();
    page.close();
  });
});
