import Quill from 'quill';
import { firstValueFrom, Observable } from 'rxjs';

import { buildQuillModules, QUILL_ROOT_CONFIG, quillHtmlValueGetter } from './quill-config';

describe('quill-config', () => {
  let host: HTMLElement;

  beforeAll(async () => {
    // Register the root custom modules the way ngx-quill's QuillService does.
    for (const customModule of QUILL_ROOT_CONFIG.customModules) {
      const implementation = await firstValueFrom(customModule.implementation as Observable<any>);
      Quill.register(customModule.path, implementation, true);
    }
  });

  beforeEach(() => {
    host = document.createElement('div');
    document.body.appendChild(host);
  });

  afterEach(() => {
    host.parentNode?.removeChild(host);
  });

  it('quillHtmlValueGetter keeps plain spaces and semantic lists', () => {
    const quill = new Quill(host, { theme: 'snow', modules: buildQuillModules() });
    quill.clipboard.dangerouslyPasteHTML('<p>two words</p><ul><li>a b</li></ul><ol><li>c</li></ol>');

    expect(quillHtmlValueGetter(quill)).toBe('<p>two words</p><ul><li>a b</li></ul><ol><li>c</li></ol>');
  });

  it('quillHtmlValueGetter keeps blank lines as <p><br></p>', () => {
    const quill = new Quill(host, { theme: 'snow', modules: buildQuillModules() });
    quill.clipboard.dangerouslyPasteHTML('<p>a</p><p><br></p><p class="ql-align-center">b</p>');

    expect(quillHtmlValueGetter(quill)).toBe('<p>a</p><p><br></p><p class="ql-align-center">b</p>');
  });

  it('quillHtmlValueGetter keeps videos as iframes', () => {
    const quill = new Quill(host, { theme: 'snow', modules: buildQuillModules() });
    quill.clipboard.dangerouslyPasteHTML(
      '<iframe class="ql-video" frameborder="0" allowfullscreen="true" src="https://www.youtube.com/embed/x"></iframe>',
    );

    expect(quillHtmlValueGetter(quill)).toBe(
      '<iframe class="ql-video" frameborder="0" allowfullscreen="true" src="https://www.youtube.com/embed/x"></iframe>',
    );
  });

  it('quillHtmlValueGetter returns null for an empty editor', () => {
    const quill = new Quill(host, { theme: 'snow', modules: buildQuillModules() });

    expect(quillHtmlValueGetter(quill)).toBeNull();
  });

  it('quillHtmlValueGetter keeps escaped text that looks like an entity', () => {
    const quill = new Quill(host, { theme: 'snow', modules: buildQuillModules() });
    quill.setText('a&nbsp;b');

    expect(quillHtmlValueGetter(quill)).toBe('<p>a&amp;nbsp;b</p>');
  });

  it('the gallery image button inserts the chosen image at the cursor', () => {
    let insert: (url: string) => void;
    const quill = new Quill(host, {
      theme: 'snow',
      modules: buildQuillModules((callback) => (insert = callback)),
    });
    quill.setText('hello');
    quill.setSelection(5, 0);

    const toolbar = quill.getModule('toolbar') as any;
    toolbar.handlers.image.call(toolbar, true);
    insert('https://example.test/a.png');

    expect(quill.root.innerHTML).toBe('<p>hello<img src="https://example.test/a.png"></p>');
  });
});
