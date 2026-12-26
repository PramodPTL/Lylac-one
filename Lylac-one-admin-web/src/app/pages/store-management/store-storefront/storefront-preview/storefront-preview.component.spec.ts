import { ComponentFixture, TestBed } from '@angular/core/testing';

import { adminTestingModule } from '../../../../../testing/admin-testing';
import { newSection } from '../storefront-sections';
import { previewTheme, readableTextOn } from './preview-theme';
import { StorefrontPreviewComponent } from './storefront-preview.component';

describe('StorefrontPreviewComponent', () => {
  let fixture: ComponentFixture<StorefrontPreviewComponent>;
  const store = { name: 'City Care', shortDescription: 'Open late', description: '', cover: '', logo: '', phone: '' };
  const show = (inputs: Record<string, unknown>) => {
    Object.keys(inputs).forEach(key => fixture.componentRef.setInput(key, inputs[key]));
    fixture.detectChanges();
  };
  const one = (selector: string): HTMLElement => fixture.nativeElement.querySelector(selector);

  beforeEach(() => {
    TestBed.configureTestingModule(adminTestingModule(StorefrontPreviewComponent));
    fixture = TestBed.createComponent(StorefrontPreviewComponent);
    show({ store, settings: {}, sections: [newSection('HERO'), newSection('CATALOGUE')] });
  });

  it('follows the name, logo and colours in the form', () => {
    expect(one('.pv-names strong').textContent).toBe('City Care');
    expect(one('.pv-letter').textContent).toBe('C');
    show({ store: { ...store, name: 'New', logo: '/logo.png' }, settings: { primaryColor: '#7C3AED' } });
    expect(one('.pv-names strong').textContent).toBe('New');
    expect(one('.pv-letter')).toBeNull();
    expect(one('img.pv-logo').getAttribute('src')).toBe('/logo.png');
    expect(one('.pv').style.getPropertyValue('--pv-primary')).toBe('#7C3AED');
  });

  it('takes the banner heading, then the short description', () => {
    expect(one('.pv-hero b').textContent).toBe('Open late');
    show({ sections: [{ ...newSection('HERO'), title: 'Hello' }] });
    expect(one('.pv-hero b').textContent).toBe('Hello');
  });

  it('leaves out hidden sections and keeps the order', () => {
    show({ sections: [
      { ...newSection('FAQ'), title: 'Second' }, { ...newSection('OFFER'), title: 'Gone', active: false },
      { ...newSection('CATEGORIES'), title: 'Third' }, newSection('SEARCH_TERMS'),
    ] });
    const titles = [...fixture.nativeElement.querySelectorAll('.pv-section > b')].map(title => title.textContent);
    expect(titles).toEqual(['Second', 'Third']);
  });

  it('switches between desktop and phone', () => {
    const [, phone] = fixture.nativeElement.querySelectorAll('.ly-devices button');
    phone.click();
    fixture.detectChanges();
    expect(phone.getAttribute('aria-pressed')).toBe('true');
    expect(one('.ly-frame').classList).toContain('ly-phone');
  });
});

describe('previewTheme', () => {
  it('shows the standard look for empty and half-typed values', () => {
    expect(previewTheme(null).primary).toBe('#0F766E');
    expect(previewTheme({ primaryColor: '#12' }).primary).toBe('#0F766E');
    expect(previewTheme({ primaryColor: '#abc' }).primary).toBe('#abc');
  });

  it('puts readable text on a light colour', () => {
    expect(readableTextOn('#FDE047')).toBe('#111827');
    expect(readableTextOn('#0F766E')).toBe('#FFFFFF');
  });
});
