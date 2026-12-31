import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { ToastrService } from 'ngx-toastr';
import { of, throwError } from 'rxjs';

import { adminTestingModule, signInTestAdmin, signOutTestAdmin } from '../../../../testing/admin-testing';
import { ConfirmService } from '../../shared/ui/confirm-dialog/confirm.service';
import { StoreService } from '../services/store.service';
import { newSection } from './storefront-sections';
import { StoreStorefrontComponent } from './store-storefront.component';

describe('StoreStorefrontComponent', () => {
  let fixture: ComponentFixture<StoreStorefrontComponent>;
  let page: StoreStorefrontComponent;
  let stores: jasmine.SpyObj<StoreService>;
  let confirm: jasmine.SpyObj<ConfirmService>;

  const legacy = { sectionType: 'HERO', title: 'Hello', configuration: null, displayOrder: 1, active: true };
  const settings = { themeConfig: { primaryColor: '#112233', footerStyle: 'dark' }, businessHours: [],
    homepageSections: [legacy],
    policies: [{ policyType: 'RETURN', title: 'Returns', content: '7 days', active: true }],
    socialLinks: [{ platform: 'FACEBOOK', url: 'https://facebook.com/city', displayOrder: 1, active: true }] };
  const saved = { name: 'City Care', logo: null, profile: { slug: 'city', shortDescription: 'Open late' } };

  beforeEach(() => {
    signInTestAdmin();
    stores = jasmine.createSpyObj('StoreService', ['getStore', 'getStorefrontSettings', 'updateStorefrontSettings',
      'changeProfile', 'addStoreLogo', 'removeStoreLogo']);
    stores.getStore.and.returnValue(of(saved));
    stores.getStorefrontSettings.and.returnValue(of(settings));
    stores.updateStorefrontSettings.and.callFake((_, body) => of(body));
    stores.changeProfile.and.returnValue(of(null));
    confirm = jasmine.createSpyObj('ConfirmService', ['ask']);
    TestBed.configureTestingModule(adminTestingModule(StoreStorefrontComponent, {
      providers: [
        { provide: StoreService, useValue: stores },
        { provide: ConfirmService, useValue: confirm },
        { provide: ToastrService, useValue: jasmine.createSpyObj('ToastrService', ['success', 'error']) },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ code: 'CITY' }) } } },
      ],
    }));
    fixture = TestBed.createComponent(StoreStorefrontComponent);
    page = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(signOutTestAdmin);

  const type = (control: string, value: string) => {
    page.details.get(control).setValue(value);
    page.details.get(control).markAsDirty();
  };
  const paint = (value: string) => {
    page.theme.get('primaryColor').setValue(value);
    page.theme.get('primaryColor').markAsDirty();
  };

  it('sends nothing while nothing changed', () => {
    page.save();
    expect(page.dirty).toBeFalse();
    expect(stores.changeProfile).not.toHaveBeenCalled();
    expect(stores.updateStorefrontSettings).not.toHaveBeenCalled();
  });

  it('saves only the texts when only they changed', () => {
    type('name', ' City Care Plus ');
    page.save();
    expect(stores.changeProfile).toHaveBeenCalledOnceWith('CITY', 'City Care Plus',
      { shortDescription: 'Open late', description: '', coverImageUrl: '' });
    expect(stores.updateStorefrontSettings).not.toHaveBeenCalled();
    expect(page.dirty).toBeFalse();
    expect(page.saved).toBeTrue();
  });

  it('keeps an untouched home page as it was stored when a colour is saved', () => {
    paint('#445566');
    page.save();
    const body = stores.updateStorefrontSettings.calls.mostRecent().args[1];
    expect(body.homepageSections).toEqual([legacy]);
    expect(body.themeConfig.primaryColor).toBe('#445566');
    expect(body.themeConfig.footerStyle).toBe('dark');
    expect('policies' in body).toBeFalse();
    expect('socialLinks' in body).toBeFalse();
  });

  it('adds, changes and removes policies', () => {
    expect(page.missingPolicies).toEqual(['DELIVERY', 'PRIVACY', 'TERMS']);
    page.addPolicy('PRIVACY');
    page.save();
    expect(stores.updateStorefrontSettings).not.toHaveBeenCalled(); // it has no text yet
    page.policies.at(1).patchValue({ title: ' Privacy ', content: ' We keep your data here. ' });
    page.policies.at(0).patchValue({ active: false });
    page.save();
    const body = stores.updateStorefrontSettings.calls.mostRecent().args[1];
    expect(body.policies).toEqual([
      { policyType: 'RETURN', title: 'Returns', content: '7 days', active: false },
      { policyType: 'PRIVACY', title: 'Privacy', content: 'We keep your data here.', active: true },
    ]);
    expect('socialLinks' in body).toBeFalse();
    expect(page.dirty).toBeFalse();
    page.removePolicy(0);
    page.save();
    expect(stores.updateStorefrontSettings.calls.mostRecent().args[1].policies.length).toBe(1);
  });

  it('saves social links with a full address only', () => {
    const field = page.social.get('INSTAGRAM');
    field.markAsDirty();
    for (const wrong of ['instagram.com/city', 'http://instagram.com/city', 'javascript:alert(1)']) {
      field.setValue(wrong);
      page.save();
    }
    expect(stores.updateStorefrontSettings).not.toHaveBeenCalled();
    field.setValue('https://instagram.com/city');
    page.save();
    const body = stores.updateStorefrontSettings.calls.mostRecent().args[1];
    expect(body.socialLinks.map(link => link.platform)).toEqual(['FACEBOOK', 'INSTAGRAM']);
    expect('policies' in body).toBeFalse();
  });

  it('sends the arranged sections once they changed', () => {
    page.sections.push(newSection('CATALOGUE'));
    page.sectionsChanged = true;
    page.save();
    const sections = stores.updateStorefrontSettings.calls.mostRecent().args[1].homepageSections;
    expect(sections.length).toBe(page.savedSections.length);
    expect(sections.every(section => JSON.parse(section.configuration).v === 1)).toBeTrue();
  });

  it('says which part was not saved and keeps that part open', () => {
    stores.updateStorefrontSettings.and.returnValue(throwError(() => ({ error: { message: 'No such colour' } })));
    type('name', 'New name');
    paint('#445566');
    page.save();
    fixture.detectChanges();
    expect(page.details.dirty).toBeFalse();
    expect(page.lookChanged).toBeTrue();
    expect(page.problems).toEqual({ look: 'No such colour' });
    expect(fixture.nativeElement.querySelector('.ly-save-state').textContent).toContain('No such colour');
  });

  it('does not save a store without a name or with a wrong colour', () => {
    type('name', '   ');
    page.save();
    type('name', 'Fine');
    paint('red');
    page.save();
    expect(stores.changeProfile).not.toHaveBeenCalled();
    expect(stores.updateStorefrontSettings).not.toHaveBeenCalled();
  });

  it('asks before leaving with unsaved changes', () => {
    let leave: boolean;
    page.canDeactivate().subscribe(answer => leave = answer);
    expect(leave).toBeTrue();
    expect(confirm.ask).not.toHaveBeenCalled();
    page.sectionsChanged = true;
    confirm.ask.and.returnValue(of(false));
    page.canDeactivate().subscribe(answer => leave = answer);
    expect(leave).toBeFalse();
    const event = new Event('beforeunload', { cancelable: true });
    page.beforeUnload(event);
    expect(event.defaultPrevented).toBeTrue();
  });

  it('uploads a logo at once without touching unsaved texts', () => {
    type('name', 'Unsaved');
    stores.addStoreLogo.and.returnValue(of(null));
    stores.getStore.and.returnValue(of({ ...saved, logo: { path: '/static/logo.png' } }));
    const file = new File(['x'], 'logo.png', { type: 'image/png' });
    page.pickLogo({ target: { files: [file], value: '' } } as any);
    expect(stores.addStoreLogo).toHaveBeenCalledOnceWith('CITY', file);
    expect(page.logo).toContain('/static/logo.png');
    expect(page.details.value.name).toBe('Unsaved');
  });

  it('refuses a logo that is not a picture', () => {
    page.pickLogo({ target: { files: [new File(['x'], 'a.pdf', { type: 'application/pdf' })], value: '' } } as any);
    expect(stores.addStoreLogo).not.toHaveBeenCalled();
    expect(page.logoError).toBeTruthy();
  });

  it('shows an error with a way to try again', () => {
    stores.getStorefrontSettings.and.returnValue(throwError(() => ({ status: 500 })));
    fixture = TestBed.createComponent(StoreStorefrontComponent);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('ngx-error-state')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('.ly-controls')).toBeNull();
  });
});
