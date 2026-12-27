import { ComponentFixture, TestBed } from '@angular/core/testing';
import { TranslateService } from '@ngx-translate/core';
import { ToastrService } from 'ngx-toastr';

import { adminTestingModule } from '../../../../../testing/admin-testing';
import { wasShared } from '../../../shared/utils/share-link';
import { ShareStoreComponent } from './share-store.component';

describe('ShareStoreComponent', () => {
  let fixture: ComponentFixture<ShareStoreComponent>;
  const toastr = jasmine.createSpyObj('ToastrService', ['success', 'error']);
  const url = 'https://shop.test/city-care';

  beforeEach(() => {
    toastr.success.calls.reset();
    toastr.error.calls.reset();
    TestBed.configureTestingModule(adminTestingModule(ShareStoreComponent, {
      providers: [{ provide: ToastrService, useValue: toastr }],
    }));
    spyOn(TestBed.inject(TranslateService), 'instant').and.callFake((key: any, words: any) =>
      words ? `${words.name} & you: ${words.url}` : key);
    fixture = TestBed.createComponent(ShareStoreComponent);
    Object.entries({ code: 'CITY', name: 'City Care', url }).forEach(([key, value]) =>
      fixture.componentRef.setInput(key, value));
    fixture.detectChanges();
  });

  afterEach(() => localStorage.removeItem('ly.link-copied.CITY'));

  it('copies the address and remembers it for the setup list', async () => {
    const write = spyOn(navigator.clipboard, 'writeText').and.resolveTo();
    await fixture.componentInstance.copy();
    expect(write).toHaveBeenCalledOnceWith(url);
    expect(toastr.success).toHaveBeenCalledTimes(1);
    expect(wasShared('CITY')).toBeTrue();
  });

  it('says so when the browser refuses to copy', async () => {
    spyOn(navigator.clipboard, 'writeText').and.rejectWith(new Error('denied'));
    await fixture.componentInstance.copy();
    expect(toastr.error).toHaveBeenCalledTimes(1);
    expect(wasShared('CITY')).toBeFalse();
  });

  it('opens WhatsApp with the whole message', () => {
    const link = new URL(fixture.nativeElement.querySelector('.ly-share-actions a').href);
    expect(link.origin + link.pathname).toBe('https://wa.me/');
    expect(link.searchParams.get('text')).toBe(`City Care & you: ${url}`);
  });
});
