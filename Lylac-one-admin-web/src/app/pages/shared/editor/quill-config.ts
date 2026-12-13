/**
 * Rich-text editor (ngx-quill) configuration shared by the admin forms.
 * Replaces the former summernote toolbars. `buildQuillModules` returns the
 * `[modules]` input for `<quill-editor>`; pass `onGallery` to make the image
 * button open the store image gallery instead of inserting a local file.
 * Bind `quillHtmlValueGetter` as `[valueGetter]` on every editor, and pass
 * `QUILL_ROOT_CONFIG` to `QuillModule.forRoot` (see below).
 */
import { QuillConfig } from 'ngx-quill';
import { defer } from 'rxjs';
import { map } from 'rxjs/operators';

export const QUILL_TOOLBAR = [
  ['bold', 'italic', 'underline', 'strike'],
  [{ script: 'sub' }, { script: 'super' }],
  [{ font: [] }, { size: ['small', false, 'large', 'huge'] }],
  [{ color: [] }, { background: [] }],
  [{ header: [1, 2, 3, 4, 5, 6, false] }],
  [{ list: 'ordered' }, { list: 'bullet' }, { align: [] }],
  ['link', 'image', 'video'],
  ['clean'],
];

export type QuillGalleryHandler = (insert: (url: string) => void) => void;

export function buildQuillModules(onGallery?: QuillGalleryHandler): any {
  const toolbar: any = { container: QUILL_TOOLBAR };
  if (onGallery) {
    toolbar.handlers = {
      image(this: any) {
        const quill = this.quill;
        const range = quill.getSelection(true);
        onGallery((url: string) => {
          const index = range ? range.index : quill.getLength();
          quill.insertEmbed(index, 'image', url, 'user');
        });
      },
    };
  }
  return { toolbar };
}

const EMPTY_EDITOR_HTML = ['<p></p>', '<div></div>', '<p><br></p>', '<div><br></div>'];

/**
 * HTML value for the form model. ngx-quill uses quill 2's `getSemanticHTML()`,
 * which differs from the quill 1 output in two ways this undoes:
 * - quill 2.0.3 writes every space as `&nbsp;`, so saved text would no longer
 *   wrap where it is displayed. Quill's own text escaping never produces
 *   `&nbsp;`, so turning the entity back into a space only undoes that step.
 * - blank lines come out as `<p></p>`, which browsers show with no height;
 *   quill 1 saved them as `<p><br></p>`.
 * An empty editor gives `null`, as ngx-quill's default getter does.
 */
export const quillHtmlValueGetter = (quill: any): string | null => {
  const html: string = quill
    .getSemanticHTML()
    .replace(/&nbsp;/g, ' ')
    .replace(/<(p|h[1-6]|blockquote)((?: [^>]*)?)><\/\1>/g, '<$1$2><br></$1>');
  return EMPTY_EDITOR_HTML.includes(html) ? null : html;
};

/**
 * quill 2's video format writes a plain link (`<a href>`) into the semantic
 * HTML instead of the `<iframe class="ql-video">` that quill 1 saved. This
 * subclass keeps the iframe. quill is loaded lazily by ngx-quill, so the
 * format is built from the same dynamic import.
 */
const iframeVideoFormat$ = defer(() => import('quill')).pipe(
  map((quillImport: any) => {
    const quill = quillImport.default?.default ?? quillImport.default ?? quillImport;
    const videoFormat = quill.import('formats/video');
    return class IframeVideo extends videoFormat {
      html(): string {
        return this.domNode.outerHTML;
      }
    };
  }),
);

/** Root ngx-quill config: registers the iframe video format once. */
export const QUILL_ROOT_CONFIG: QuillConfig = {
  customModules: [{ path: 'formats/video', implementation: iframeVideoFormat$ }],
  suppressGlobalRegisterWarning: true,
};
